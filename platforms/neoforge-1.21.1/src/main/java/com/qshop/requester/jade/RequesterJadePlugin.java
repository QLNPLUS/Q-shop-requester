package com.qshop.requester.jade;

import com.qshop.requester.RequesterBlock;
import com.qshop.requester.RequesterBlockEntity;
import com.qshop.requester.RequesterInterval;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.theme.IThemeHelper;

/**
 * Jade 兼容：在请求器的悬浮信息里显示工作状态。
 *
 * <p>显示内容：启用状态 + 下次请求倒计时。</p>
 * <p>用主题色标记状态：绿色=启用，红色=禁用。</p>
 *
 * <p>服务端只负责把状态写进 {@link CompoundTag}，客户端只读不写，
 * 因此请求器在纯服务端运行时不会触发任何 Jade 代码。</p>
 */
@WailaPlugin("qshop_requester")
public class RequesterJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new DataProvider(), RequesterBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new ComponentProvider(), RequesterBlock.class);
    }

    /** 把启用状态和工作状态写进发给客户端的数据包。 */
    private static class DataProvider implements IServerDataProvider<BlockAccessor> {
        private static final ResourceLocation UID =
                ResourceLocation.fromNamespaceAndPath("qshop_requester", "work_state");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            BlockEntity blockEntity = accessor.getBlockEntity();
            if (blockEntity instanceof RequesterBlockEntity box) {
                data.putBoolean("enabled", box.enabled());
                data.putInt("intervalTicks", box.intervalTicks());
                data.putBoolean("powered", box.powered());

                // 计算剩余时间（tick）：尚未开始计时或刚刚触发时，回退成一个完整间隔，
                // 这样玩家总能看到倒计时，而不是一行空着的面板。
                long now = box.getGameTime();
                long nextTrade = box.nextTradeTick();
                int remainingTicks;
                if (nextTrade > now) {
                    remainingTicks = (int) (nextTrade - now);
                } else {
                    remainingTicks = box.intervalTicks();
                }
                data.putInt("remainingTicks", remainingTicks);
            }
        }
    }

    /** 显示启用状态、工作状态颜色和倒计时。 */
    private static class ComponentProvider implements IBlockComponentProvider {
        private static final ResourceLocation UID =
                ResourceLocation.fromNamespaceAndPath("qshop_requester", "work_state");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("enabled")) {
                return;
            }

            boolean enabled = data.getBoolean("enabled");
            boolean powered = data.getBoolean("powered");
            IThemeHelper theme = IThemeHelper.get();

            // 用颜色标记工作状态（Jade 15 的主题色在 dark 主题下偏白/偏浅，这里显式着色）
            Component statusText;
            if (powered) {
                // 红石信号关停：红色
                statusText = Component.translatable("qshop_requester.jade.powered")
                        .withStyle(net.minecraft.ChatFormatting.RED);
            } else {
                statusText = enabled
                        ? Component.translatable("qshop_requester.jade.enabled")
                                .withStyle(net.minecraft.ChatFormatting.GREEN)
                        : Component.translatable("qshop_requester.jade.disabled")
                                .withStyle(net.minecraft.ChatFormatting.RED);
            }

            tooltip.add(Component.translatable("qshop_requester.jade.working", statusText));

            // 显示倒计时（禁用时也显示剩余时间）。
            // Round up only the display; the server still tracks and sends actual ticks.
            int interval = data.getInt("intervalTicks");
            if (RequesterInterval.jadeSubSecond(interval)) {
                tooltip.add(Component.translatable(interval == 1 ? "qshop_requester.jade.interval_one_tick"
                        : "qshop_requester.jade.interval_ticks", interval));
            } else if (interval > 0) {
                tooltip.add(Component.translatable("qshop_requester.jade.interval", time(interval)));
            }
            int remainingTicks = data.getInt("remainingTicks");
            if (RequesterInterval.jadeShowsCountdown(interval, remainingTicks)) {
                tooltip.add(Component.translatable("qshop_requester.jade.countdown", time(remainingTicks)));
            }
        }

        private static Component time(int ticks) {
            return Component.translatable("qshop_requester.jade.time_seconds", RequesterInterval.jadeSeconds(ticks));
        }
    }
}
