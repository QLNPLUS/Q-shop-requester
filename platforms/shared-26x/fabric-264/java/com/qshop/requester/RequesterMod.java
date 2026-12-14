package com.qshop.requester;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class RequesterMod implements ModInitializer {
    public static final String MODID = "qshop_requester";
    private static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "requester");
    public static final RequesterBlock REQUESTER = Registry.register(BuiltInRegistries.BLOCK, ID,
            new RequesterBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, ID)).mapColor(MapColor.WOOD)
                    .strength(2.5F, 2.5F).sound(BlockSoundSets.WOOD)));
    public static final Item REQUESTER_ITEM = Registry.register(BuiltInRegistries.ITEM, ID,
            new BlockItem(REQUESTER, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, ID))));
    public static final BlockEntityType<RequesterBlockEntity> REQUESTER_ENTITY =
            Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ID,
                    FabricBlockEntityTypeBuilder.create(RequesterBlockEntity::new, REQUESTER).build());
    public static final MenuType<RequesterMenu> REQUESTER_MENU =
            Registry.register(BuiltInRegistries.MENU, ID,
                    new ExtendedMenuType<RequesterMenu, BlockPos>(RequesterMenu::new, BlockPos.STREAM_CODEC));

    @Override public void onInitialize() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ID, FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.qshop_requester"))
                .icon(REQUESTER_ITEM::getDefaultInstance)
                .displayItems((params, out) -> out.accept(REQUESTER_ITEM)).build());
        ItemStorage.SIDED.registerForBlockEntity((box, side) -> side == null ? null
                : side == Direction.DOWN ? ContainerStorage.of(box.purchased(), side)
                : ContainerStorage.of(box.supplied(), side), REQUESTER_ENTITY);
        RequesterNetwork.init();
    }
}
