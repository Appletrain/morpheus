package org.agmas.morpheus.client;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.level.GameType;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.noellesroles.client.PlayerPaginationHelper;
import org.agmas.noellesroles.client.RoleScreenHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 美梦无尽的选人面板：形态照搬 SwapperPanel，走 RoleScreenHelper 分页加搜索。 */
public final class DreamPanel implements LimitedInventoryScreen.PanelAdapter {

    private static final PlayerPaginationHelper.PaginationTextProvider PAGINATION_TEXT =
            new PlayerPaginationHelper.PaginationTextProvider() {
                @Override
                public String getPageTranslationKey() {
                    return "hud.pagination.page";
                }

                @Override
                public String getPrevTranslationKey() {
                    return "hud.pagination.prev";
                }

                @Override
                public String getNextTranslationKey() {
                    return "hud.pagination.next";
                }
            };

    private final LimitedInventoryScreen screen;
    private final List<DreamPlayerWidget> widgets = new ArrayList<>();
    private RoleScreenHelper<PlayerInfo> roleScreenHelper;

    public DreamPanel(LimitedInventoryScreen screen) {
        this.screen = screen;
    }

    private RoleScreenHelper<PlayerInfo> helper() {
        if (roleScreenHelper == null) {
            roleScreenHelper = new RoleScreenHelper<>(
                    Minecraft.getInstance().player,
                    MorpheusRole.MORPHEUS,
                    this::createWidget,
                    PAGINATION_TEXT,
                    null,
                    this::getEligiblePlayers);
        }
        return roleScreenHelper;
    }

    private Button createWidget(int x, int y, PlayerInfo info, int index) {
        DreamPlayerWidget widget = new DreamPlayerWidget(x, y, info);
        screen.addDrawableChild(widget);
        widgets.add(widget);
        return widget;
    }

    private List<PlayerInfo> getEligiblePlayers() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return List.of();
        }
        UUID me = mc.player.getUUID();
        List<PlayerInfo> out = new ArrayList<>();
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            if (me.equals(info.getProfile().getId())) {
                continue;
            }
            if (info.getGameMode() != GameType.ADVENTURE) {
                continue;
            }
            out.add(info);
        }
        return out;
    }

    @Override
    public void beforeInit() {
        helper();
    }

    @Override
    public void afterInit() {
        widgets.clear();
        helper().onInit(screen);
    }

    @Override
    public void beforeRender(net.minecraft.client.gui.GuiGraphics context, int mouseX, int mouseY, float delta) {
        for (DreamPlayerWidget w : widgets) {
            w.updateSeatState();
        }
        helper().onRender(context, screen);
    }
}
