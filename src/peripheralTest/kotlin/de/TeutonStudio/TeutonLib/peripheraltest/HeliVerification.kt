package de.TeutonStudio.TeutonLib.peripheraltest

import dan200.computercraft.shared.computer.blocks.ComputerBlockEntity
import dan200.computercraft.shared.computer.core.ServerComputer
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemFullBlockEntity
import de.TeutonStudio.TeutonLib.integration.peripheral.LinkIdentity
import de.TeutonStudio.TeutonLib.integration.peripheral.LinkRegistry
import de.TeutonStudio.TeutonLib.integration.peripheral.PeripheralLinkBlockEntity
import de.TeutonStudio.TeutonLib.integration.peripheral.PeripheralLinks
import de.TeutonStudio.TeutonLib.integration.peripheral.heli.GyroscopicBearingAccess
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.common.util.FakePlayerFactory
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.nio.file.StandardOpenOption
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

/** Actual CraftOS calls over direct, wired and Peripheral Link paths, not method reflection alone. */
internal object HeliVerification {
    private val origin = BlockPos(32, 200, 32)
    private var computer: ServerComputer? = null
    private val gyros = mutableListOf<BlockPos>()

    fun run(level: ServerLevel, action: String): String {
        if (action == "result") {
            val mount = checkNotNull(computer).createRootMount()!!
            if (!mount.exists("heli-result")) return "WAITING"
            return mount.openForRead("heli-result").use {
                val buffer = ByteBuffer.allocate(8192)
                it.read(buffer); buffer.flip(); StandardCharsets.UTF_8.decode(buffer).toString()
            }
        }
        if (action == "expired") {
            check(gyros.all { (level.getBlockEntity(it) as GyroscopicBearingAccess).`teutonlib$activeLuaTiltTarget`() == null }) {
                "Gyro target survived its timeout"
            }
            return "PASS heli_expired"
        }
        if (action == "cleanup") {
            computer?.shutdown()
            for (x in -1..7) for (y in -1..2) for (z in -1..3) level.removeBlock(origin.offset(x,y,z), false)
            LinkRegistry.validate()
            level.setChunkForced(origin.x shr 4, origin.z shr 4, false)
            return "PASS heli_cleanup"
        }
        check(action in setOf("start", "start_directional", "start_cli")) { "Unknown heli verification action" }
        level.setChunkForced(origin.x shr 4, origin.z shr 4, true)
        fun block(id: String) = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id))
        fun place(pos: BlockPos, id: String) { level.setBlockAndUpdate(pos, block(id).defaultBlockState()) }
        for (x in -1..7) for (z in -1..3) level.setBlockAndUpdate(origin.offset(x,-1,z), Blocks.IRON_BLOCK.defaultBlockState())
        place(origin, "computercraft:computer_advanced")
        val target = level.getBlockEntity(origin) as ComputerBlockEntity
        val identity = UUID.randomUUID()
        (target as LinkIdentity).`teutonlib$linkTarget`(identity)
        val gyroId = if (action == "start_directional") "simulated_addition:directional_gyroscopic_propeller_bearing"
            else "aeronautics:gyroscopic_propeller_bearing"
        check(BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(gyroId))) { "Missing mandatory test block $gyroId" }
        gyros.clear()
        for (pos in listOf(origin.east(), origin.south().east(), origin.east(4))) {
            place(pos, gyroId);gyros.add(pos)
        }
        place(origin.above(), "simulated:gimbal_sensor")
        place(origin.south(2), "simulated:gimbal_sensor")
        place(origin.east(5), "simulated:gimbal_sensor")
        place(origin.east(6), "simulated:optical_sensor")
        place(origin.south(), "computercraft:wired_modem_full")
        (level.getBlockEntity(origin.south()) as WiredModemFullBlockEntity).use(FakePlayerFactory.getMinecraft(level))
        for (pos in listOf(origin.east(4),origin.east(5),origin.east(6))) {
            level.setBlockAndUpdate(pos.above(), PeripheralLinks.BLOCK.get().defaultBlockState())
            val link = level.getBlockEntity(pos.above()) as PeripheralLinkBlockEntity
            link.target(identity);LinkRegistry.register(link)
        }
        LinkRegistry.validate()
        computer = target.createServerComputer()
        val mount = computer!!.createRootMount()!!
        if (mount.exists("heli-result")) mount.delete("heli-result")
        fun write(name: String, contents: String) {
            mount.openFile(name,setOf(StandardOpenOption.WRITE,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING)).use {
                it.write(StandardCharsets.UTF_8.encode(contents))
            }
        }
        if (action == "start_cli") {
            val source = Path.of(checkNotNull(System.getProperty("teutonlib.heliSource")))
            write("heli.lua", Files.readString(source.resolve("heli.lua")))
            if (!mount.exists("hsp")) mount.makeDirectory("hsp")
            Files.list(source.resolve("hsp")).use { files ->
                files.filter { it.fileName.toString().endsWith(".lua") }.forEach {
                    write("hsp/" + it.fileName.toString(), Files.readString(it))
                }
            }
            write("heli-config.cfg", "{version=4,pads={base={}},selectedPad='base',sensors={auxiliary={}},transmission={mode='peripheral'}}")
        }
        val program = if (action == "start_cli") """
            local function result(s) local f=assert(fs.open('heli-result','w'));f.write(s);f.close() end
            local ok,err=pcall(function()
              -- The responder deliberately keeps its session private; the real CLI
              -- must discover it across the program environment through CraftOS events.
              parallel.waitForAll(function()
                for _,expected in ipairs({'land','abort'}) do
                  local _,request=os.pullEvent('hsp_session_request')
                  os.queueEvent('hsp_session_reply',request,{id='native-cli',tick=os.epoch('utc')})
                  local _,id,command,pad=os.pullEvent('hsp_command')
                  assert(id=='native-cli' and command==expected and pad=='base','wrong CLI event')
                end
              end,function()
                assert(shell.run('heli.lua','land','base'))
                assert(shell.run('heli.lua','abort'))
              end)
              result('PASS heli native_cli land/abort across program environments')
            end)
            if not ok then result('FAIL '..tostring(err)) end
        """.trimIndent() else """
            local function result(s) local f=assert(fs.open('heli-result','w'));f.write(s);f.close() end
            local ok,err=pcall(function()
              sleep(1)
              local direct,wired,linked=0,0,0
              for _,name in ipairs(peripheral.getNames()) do
                local p=assert(peripheral.wrap(name))
                if type(p.setTargetDirection)=='function' then
                  assert(type(p.adjustTilt)=='function' and type(p.setTargetDirection)=='function','missing gyro methods: '..name)
                  p.setTargetDirection({x=0,y=1,z=0});p.adjustTilt({deltaPitch=1,deltaRoll=-1})
                  assert(not pcall(p.setTargetDirection,{x=0,y=0,z=0}))
                  assert(not pcall(p.adjustTilt,{deltaPitch=1,deltaRoll=1,extra=1}))
                  if name:find('cc_aeroworks:link_',1,true) then linked=linked+1
                  elseif name:find('gyroscopic_propeller_bearing',1,true) then wired=wired+1 else direct=direct+1 end
                end
              end
              assert(direct>=1 and wired>=1 and linked>=1,('gyro paths %d/%d/%d'):format(direct,wired,linked))
              local count=0
              for _,p in ipairs({peripheral.find('gimbal_sensor')}) do
                assert(#p.getAngles()==2 and #p.getAnglesRad()==2,'legacy gimbal format')
                local r=p.getRotation();assert(#r==3 and r[2]>=0 and r[2]<360)
                assert(type(p.getPitch())=='number' and type(p.getRoll())=='number' and type(p.getYaw())=='number')
                assert(#p.getRotaion()==3);count=count+1
              end
              assert(count>=3,'gimbal paths missing')
              local optical=assert(peripheral.find('optical_sensor',function(_,p) return type(p.getLocalDirection)=='function' end))
              local d=optical.getLocalDirection();assert(d.x*d.x+d.y*d.y+d.z*d.z==1)
              sleep(1.25)
              result('PASS heli paths='..direct..'/'..wired..'/'..linked..' gimbals='..count)
            end)
            if not ok then result('FAIL '..tostring(err)) end
        """.trimIndent()
        write("startup.lua", program)
        computer!!.turnOn()
        return "STARTED heli"
    }
}
