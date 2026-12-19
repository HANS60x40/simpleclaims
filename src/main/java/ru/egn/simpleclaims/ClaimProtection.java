package ru.egn.simpleclaims;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Iterator;

/** Защита приватов: чужие игроки не могут ломать, ставить и использовать блоки. */
public class ClaimProtection {

    private static boolean canEdit(Player player, Level level, BlockPos pos) {
        if (player == null || player.hasPermissions(2)) return true;
        Claim claim = ClaimManager.get(level.dimension().location().toString(), pos.getX(), pos.getZ());
        if (claim == null) return true;
        return claim.canEdit(player.getUUID());
    }

    private static void deny(Player player) {
        player.displayClientMessage(Component.literal("\u00a7cЭто чужой приват!"), true);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;
        Player player = event.getPlayer();
        if (!canEdit(player, level, event.getPos())) {
            event.setCanceled(true);
            deny(player);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.PlaceEvent event) {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;
        Player player = event.getPlayer();
        if (!canEdit(player, level, event.getPos())) {
            event.setCanceled(true);
            deny(player);
        }
    }

    /** Открытие сундуков, дверей, кнопок и установка блоков через ПКМ — тоже под защитой. */
    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;
        if (!canEdit(event.getEntity(), level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** Взрывы (криперы, ТНТ) не разрушают блоки внутри приватов. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = (Level) event.getLevel();
        String dim = level.dimension().location().toString();
        Iterator<BlockPos> it = event.getAffectedBlocks().iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            if (ClaimManager.get(dim, pos.getX(), pos.getZ()) != null) {
                it.remove();
            }
        }
    }
}
