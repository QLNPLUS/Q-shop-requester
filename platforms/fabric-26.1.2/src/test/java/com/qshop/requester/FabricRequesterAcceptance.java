package com.qshop.requester;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class FabricRequesterAcceptance {
    private static int checks;
    private static RegistryAccess registries;

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        RequesterNoticeAcceptance.verify(message -> {
            var codec = net.minecraft.network.chat.ComponentSerialization.CODEC;
            var ops = com.mojang.serialization.JsonOps.INSTANCE;
            return codec.parse(ops, codec.encodeStart(ops, message).getOrThrow()).getOrThrow();
        });
        // 26.1 binds prototypes after the static registry bootstrap. Use vanilla's
        // real component initializers before constructing component-tested stacks.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
                .build(net.minecraft.data.registries.VanillaRegistries.createLookup())
                .forEach(components -> components.apply());
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        testInventory();
        testWire();
        System.out.println("Fabric 26.1.2 Requester native acceptance passed: " + checks + " checks");
    }

    private static void testInventory() {
        var changes = new AtomicInteger();
        var input = new RequesterInventory(true, changes::incrementAndGet);
        var output = new RequesterInventory(false, changes::incrementAndGet);
        var stack = new ItemStack(Items.OAK_LOG, 63);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("QA Named Oak"));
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
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        input.save(out);
        restored.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, out.buildResult()));
        check(restored.getStackInSlot(0).isEmpty());
        check(restored.getStackInSlot(11).getCount() == 64);
        check(ItemStack.isSameItemSameComponents(restored.getStackInSlot(11), stack));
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
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            RequesterNetwork.Controls.CODEC.encode(buf, controls);
            check(RequesterNetwork.Controls.CODEC.decode(buf).equals(controls) && !buf.isReadable());
            buf.clear();
            RequesterNetwork.PickerChoice.CODEC.encode(buf, choice);
            check(RequesterNetwork.PickerChoice.CODEC.decode(buf).equals(choice) && !buf.isReadable());
            buf.clear();
            RequesterNetwork.Controls.CODEC.encode(buf, controls);
            buf.writeByte(0);
            try {
                RequesterNetwork.Controls.CODEC.decode(buf);
                throw new AssertionError("Trailing payload data was accepted");
            } catch (IllegalArgumentException expected) {
                check(true);
            }
            buf.clear();
            var icon = new ItemStack(Items.DIAMOND);
            icon.set(DataComponents.CUSTOM_NAME, Component.literal("Visible QA preview"));
            var card = new RequesterNetwork.ShopCard("fixture", "Fixture", icon);
            var list = new RequesterNetwork.PickerList(menu, token, java.util.List.of(card));
            RequesterNetwork.PickerList.CODEC.encode(buf, list);
            var roundTrip = RequesterNetwork.PickerList.CODEC.decode(buf);
            check(roundTrip.menu().equals(menu) && roundTrip.token().equals(token));
            check(roundTrip.shops().size() == 1 && roundTrip.shops().getFirst().id().equals("fixture"));
            check(ItemStack.isSameItemSameComponents(icon, roundTrip.shops().getFirst().icon()));
        } finally {
            buf.release();
        }
    }

    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("check " + checks);
    }
}
