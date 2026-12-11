package de.TeutonStudio.TeutonLib.integration.peripheral.heli

import dan200.computercraft.api.peripheral.IPeripheral
import dan200.computercraft.api.lua.LuaFunction
import dev.eriksonn.aeronautics.content.blocks.propeller.bearing.gyroscopic_propeller_bearing.GyroscopicPropellerBearingBlockEntity

class GyroscopicBearingPeripheral(val blockEntity: GyroscopicPropellerBearingBlockEntity) : IPeripheral {
    // CC only discovers instance methods on an explicitly supplied peripheral.
    // GenericSource methods decorate generic peripherals, not getTarget().
    @LuaFunction(mainThread = true)
    fun adjustTilt(values: Map<*, *>) = BearingControl.adjustTilt(blockEntity, values)

    @LuaFunction(mainThread = true)
    fun setTargetDirection(values: Map<*, *>) = BearingControl.setTargetDirection(blockEntity, values)

    override fun getType(): String = "gyroscopic_propeller_bearing"
    override fun getTarget(): Any = blockEntity
    override fun equals(other: IPeripheral?): Boolean =
        other is GyroscopicBearingPeripheral && other.blockEntity === blockEntity
}
