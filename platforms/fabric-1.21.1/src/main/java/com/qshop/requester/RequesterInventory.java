package com.qshop.requester;

import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;

/** Same slots serve GUI/drops/settlement and Fabric's side-limited inventory storage. */
final class RequesterInventory extends SimpleContainer implements WorldlyContainer {
    private static final int SIZE = 12;
    private final boolean input;
    private final Runnable dirty;
    RequesterInventory(boolean input, Runnable dirty) { super(SIZE); this.input = input; this.dirty = dirty; }
    int getSlots() { return SIZE; }
    int getSlotLimit(int slot) { return getMaxStackSize(); }
    boolean isItemValid(int slot, ItemStack stack) { return canPlaceItem(slot, stack); }
    ItemStack getStackInSlot(int slot) { return getItem(slot); }
    void setStackInSlot(int slot, ItemStack s) { setItem(slot, s); }

    @Override public void setChanged() { super.setChanged(); if (dirty != null) dirty.run(); }
    @Override public int[] getSlotsForFace(Direction face) { return IntStream.range(0, SIZE).toArray(); }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) { return input; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) { return !input; }

    // Internal settlement may put rewards and consume supplied items. Automation uses the face rules above.
    ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack old = getItem(slot);
        if (!old.isEmpty() && !ItemStack.isSameItemSameComponents(old, stack)) return stack;
        int moved = Math.min(stack.getCount(), Math.min(getMaxStackSize(), stack.getMaxStackSize()) - old.getCount());
        if (moved <= 0) return stack;
        if (!simulate) setItem(slot, stack.copyWithCount(old.getCount() + moved));
        return moved == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }
    ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack old = getItem(slot);
        int taken = Math.min(amount, old.getCount());
        if (old.isEmpty() || taken <= 0) return ItemStack.EMPTY;
        return simulate ? old.copyWithCount(taken) : removeItem(slot, taken);
    }
    CompoundTag serializeNBT(HolderLookup.Provider registries) {
        var items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; ++i) items.set(i, getItem(i));
        CompoundTag tag = new CompoundTag();
        tag.putInt("Size", SIZE);
        return ContainerHelper.saveAllItems(tag, items, registries);
    }
    void deserializeNBT(CompoundTag tag, HolderLookup.Provider registries) {
        var items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        for (int i = 0; i < SIZE; ++i) setItem(i, items.get(i));
    }
}
