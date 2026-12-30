package com.qshop.requester;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class RequesterMod implements ModInitializer {
    public static final String MODID = "qshop_requester";
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MODID, "requester");
    public static final RequesterBlock REQUESTER = Registry.register(BuiltInRegistries.BLOCK, ID,
            new RequesterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.5F, 2.5F).sound(SoundType.WOOD)));
    public static final Item REQUESTER_ITEM = Registry.register(BuiltInRegistries.ITEM, ID,
            new BlockItem(REQUESTER, new Item.Properties()));
    public static final BlockEntityType<RequesterBlockEntity> REQUESTER_ENTITY =
            Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ID,
                    BlockEntityType.Builder.of(RequesterBlockEntity::new, REQUESTER).build(null));
    public static final MenuType<RequesterMenu> REQUESTER_MENU =
            Registry.register(BuiltInRegistries.MENU, ID,
                    new ExtendedScreenHandlerType<RequesterMenu, BlockPos>(RequesterMenu::new, BlockPos.STREAM_CODEC));

    @Override public void onInitialize() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ID, FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.qshop_requester"))
                .icon(REQUESTER_ITEM::getDefaultInstance)
                .displayItems((params, out) -> out.accept(REQUESTER_ITEM)).build());
        ItemStorage.SIDED.registerForBlockEntity((box, side) -> side == null ? null
                : side == Direction.DOWN ? InventoryStorage.of(box.purchased(), side)
                : InventoryStorage.of(box.supplied(), side), REQUESTER_ENTITY);
        RequesterNetwork.init();
    }
}
