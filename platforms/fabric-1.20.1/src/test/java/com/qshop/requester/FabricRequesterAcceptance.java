package com.qshop.requester;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class FabricRequesterAcceptance {
    private static int checks;

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        RequesterNoticeAcceptance.verify(message ->
                net.minecraft.network.chat.Component.Serializer.fromJson(
                        net.minecraft.network.chat.Component.Serializer.toJson(message)));
        testInventory();
        testWire();
        System.out.println("Fabric Requester native acceptance passed: " + checks + " checks");
    }

    private static void testInventory() {
        var changes = new AtomicInteger();
        var input = new RequesterInventory(true, changes::incrementAndGet);
        var output = new RequesterInventory(false, changes::incrementAndGet);
        var stack = new ItemStack(Items.OAK_LOG, 63);
        stack.getOrCreateTag().putString("fixture", "variant");
        check(input.getSlots() == 12 && output.getSlotsForFace(Direction.DOWN).length == 12);
        check(input.canPlaceItemThroughFace(0, stack, Direction.NORTH));
        check(!input.canTakeItemThroughFace(0, stack, Direction.NORTH));
        check(!output.canPlaceItemThroughFace(0, stack, Direction.DOWN));
        check(output.canTakeItemThroughFace(0, stack, Direction.DOWN));
        check(input.insertItem(11, stack, true).isEmpty() && input.getStackInSlot(11).isEmpty());
        check(input.insertItem(11, stack, false).isEmpty());
        check(input.insertItem(11, stack.copyWithCount(2), false).getCount() == 1);
        check(input.insertItem(11, new ItemStack(Items.OAK_LOG), false).getCount() == 1);
        check(input.extractItem(11, 10, true).getCount() == 10 && input.getStackInSlot(11).getCount() == 64);
        var restored = new RequesterInventory(true, () -> {});
        restored.deserializeNBT(input.serializeNBT());
        check(restored.getStackInSlot(0).isEmpty());
        check(restored.getStackInSlot(11).getCount() == 64);
        check(ItemStack.isSameItemSameTags(restored.getStackInSlot(11), stack));
        check(changes.get() > 0);
        check(output.insertItem(0, new ItemStack(Items.DIAMOND, 3), false).isEmpty());
        check(output.extractItem(0, 5, false).getCount() == 3 && output.isEmpty());
        // The live sided Transfer API requires Fabric Loader mixins. Native server acceptance
        // exercises hopper transactions; this standalone test checks the shared inventory and side policy.
    }

    private static void testWire() {
        var menu = new RequesterNetwork.MenuRef(new BlockPos(1,64,2), 17);
        var token = UUID.fromString("a57159ab-418e-4dd4-81fa-b6b7a3501475");
        var controls = new RequesterNetwork.Controls(menu, 21, true, false, false);
        var choice = new RequesterNetwork.PickerChoice(menu, token, "synthetic", token.toString(), token.toString());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RequesterNetwork.Controls.encode(controls, buf);
            check(RequesterNetwork.Controls.decode(buf).equals(controls) && !buf.isReadable());
            buf.clear();
            RequesterNetwork.PickerChoice.encode(choice, buf);
            check(RequesterNetwork.PickerChoice.decode(buf).equals(choice) && !buf.isReadable());
        } finally {
            buf.release();
        }
    }

    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("check " + checks);
    }
}
