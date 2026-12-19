package ru.egn.simpleclaims;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Команды: /claim pos1, pos2, create, add, remove, list, info */
public class ClaimCommands {

    private static final Map<UUID, BlockPos> pos1 = new HashMap<>();
    private static final Map<UUID, BlockPos> pos2 = new HashMap<>();
    private static final Map<UUID, String> pendingDim = new HashMap<>();

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_CLAIMS = (ctx, builder) -> {
        CommandSourceStack src = ctx.getSource();
        for (List<Claim> list : ClaimManager.view().values()) {
            for (Claim c : list) {
                if (src.hasPermission(2) || (src.getPlayer() != null && c.isOwner(src.getPlayer().getUUID()))) {
                    builder.suggest(c.name);
                }
            }
        }
        return builder.buildFuture();
    };

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("claim")
                .then(Commands.literal("pos1").executes(ClaimCommands::setPos1))
                .then(Commands.literal("pos2").executes(ClaimCommands::setPos2))
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(ClaimCommands::create)))
                .then(Commands.literal("add")
                        .then(Commands.argument("claim", StringArgumentType.word()).suggests(SUGGEST_CLAIMS)
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(ClaimCommands::addMember))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("claim", StringArgumentType.word()).suggests(SUGGEST_CLAIMS)
                                .executes(ClaimCommands::removeClaim)))
                .then(Commands.literal("list").executes(ClaimCommands::list))
                .then(Commands.literal("info")
                        .then(Commands.argument("claim", StringArgumentType.word()).suggests(SUGGEST_CLAIMS)
                                .executes(ClaimCommands::info)))
        );
    }

    private static void setPos1(CommandContext<CommandSourceStack> ctx) throws Exception {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        BlockPos p = BlockPos.containing(player.position());
        pos1.put(player.getUUID(), p);
        pendingDim.put(player.getUUID(), player.level().dimension().location().toString());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "\u00a7aТочка 1: X=" + p.getX() + " Y=" + p.getY() + " Z=" + p.getZ()), false);
    }

    private static void setPos2(CommandContext<CommandSourceStack> ctx) throws Exception {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        BlockPos p = BlockPos.containing(player.position());
        pos2.put(player.getUUID(), p);
        pendingDim.put(player.getUUID(), player.level().dimension().location().toString());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "\u00a7aТочка 2: X=" + p.getX() + " Y=" + p.getY() + " Z=" + p.getZ()), false);
    }

    private static void create(CommandContext<CommandSourceStack> ctx) throws Exception {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(ctx, "name");
        UUID id = player.getUUID();
        String dim = player.level().dimension().location().toString();

        BlockPos p1 = pos1.get(id);
        BlockPos p2 = pos2.get(id);
        if (p1 == null || p2 == null) {
            ctx.getSource().sendFailure(Component.literal("\u00a7cСначала задайте точки: /claim pos1 и /claim pos2"));
            return;
        }
        String pending = pendingDim.get(id);
        if (pending == null || !pending.equals(dim)) {
            ctx.getSource().sendFailure(Component.literal("\u00a7cТочки заданы в другом измерении"));
            return;
        }
        if (ClaimManager.byName(name) != null) {
            ctx.getSource().sendFailure(Component.literal("\u00a7cПриват с таким названием уже существует"));
            return;
        }
        if (ClaimManager.countByOwner(id) >= ClaimManager.MAX_CLAIMS_PER_PLAYER) {
            ctx.getSource().sendFailure(Component.literal("\u00a7cДостигнут лимит приватов: " + ClaimManager.MAX_CLAIMS_PER_PLAYER));
            return;
        }

        Claim claim = new Claim();
        claim.name = name;
        claim.owner = id;
        claim.dimension = dim;
        claim.minX = Math.min(p1.getX(), p2.getX());
        claim.maxX = Math.max(p1.getX(), p2.getX());
        claim.minZ = Math.min(p1.getZ(), p2.getZ());
        claim.maxZ = Math.max(p1.getZ(), p2.getZ());

        int sizeX = claim.maxX - claim.minX + 1;
        int sizeZ = claim.maxZ - claim.minZ + 1;
        if (sizeX > ClaimManager.MAX_SIZE || sizeZ > ClaimManager.MAX_SIZE) {
            ctx.getSource().sendFailure(Component.literal(
                    "\u00a7cСлишком большой участок: " + sizeX + "x" + sizeZ + ", максимум " + ClaimManager.MAX_SIZE + "x" + ClaimManager.MAX_SIZE));
            return;
        }
        for (Claim other : ClaimManager.claimsIn(dim)) {
            if (claim.overlaps(other)) {
                ctx.getSource().sendFailure(Component.literal("\u00a7cЗдесь уже есть приват: " + other.name));
                return;
            }
        }

        ClaimManager.add(claim);
        ClaimManager.save(ctx.getSource().getServer());
        pos1.remove(id);
        pos2.remove(id);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "\u00a7aПриват \u00a7f" + name + "\u00a7a создан: " + sizeX + "x" + sizeZ + " блоков"), false);
    }

    private static void addMember(CommandContext<CommandSourceStack> ctx) throws Exception {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        String name = StringArgumentType.getString(ctx, "claim");
        Claim claim = ClaimManager.byName(name);
        if (claim == null) {
            src.sendFailure(Component.literal("\u00a7cПриват не найден"));
            return;
        }
        if (!claim.isOwner(player.getUUID()) && !src.hasPermission(2)) {
            src.sendFailure(Component.literal("\u00a7cЭто не ваш приват"));
            return;
        }
        var profiles = GameProfileArgument.getGameProfiles(ctx, "player");
        var profile = profiles.iterator().next();
        claim.members.add(profile.getId());
        ClaimManager.save(src.getServer());
        String memberName = profile.getName() != null ? profile.getName() : profile.getId().toString();
        src.sendSuccess(() -> Component.literal(
                "\u00a7aИгрок \u00a7f" + memberName + "\u00a7a добавлен в приват \u00a7f" + claim.name), false);
    }

    private static void removeClaim(CommandContext<CommandSourceStack> ctx) throws Exception {
        CommandSourceStack src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "claim");
        Claim claim = ClaimManager.byName(name);
        if (claim == null) {
            src.sendFailure(Component.literal("\u00a7cПриват не найден"));
            return;
        }
        ServerPlayer player = src.getPlayerOrException();
        if (!claim.isOwner(player.getUUID()) && !src.hasPermission(2)) {
            src.sendFailure(Component.literal("\u00a7cЭто не ваш приват"));
            return;
        }
        ClaimManager.remove(claim);
        ClaimManager.save(src.getServer());
        src.sendSuccess(() -> Component.literal("\u00a7aПриват \u00a7f" + claim.name + "\u00a7a удалён"), false);
    }

    private static void list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception e) {
            src.sendFailure(Component.literal("\u00a7cКоманда доступна только игрокам"));
            return;
        }
        UUID id = player.getUUID();
        StringBuilder sb = new StringBuilder("\u00a7aВаши приваты:");
        boolean any = false;
        for (List<Claim> list : ClaimManager.view().values()) {
            for (Claim c : list) {
                if (c.isOwner(id)) {
                    any = true;
                    sb.append("\n\u00a7f").append(c.name).append("\u00a77 (")
                      .append(c.maxX - c.minX + 1).append("x").append(c.maxZ - c.minZ + 1)
                      .append(" блоков, X:").append(c.minX).append("..").append(c.maxX)
                      .append(" Z:").append(c.minZ).append("..").append(c.maxZ).append(")");
                }
            }
        }
        if (!any) sb.append("\n\u00a77 пока нет");
        src.sendSuccess(() -> Component.literal(sb.toString()), false);
    }

    private static void info(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "claim");
        Claim claim = ClaimManager.byName(name);
        if (claim == null) {
            src.sendFailure(Component.literal("\u00a7cПриват не найден"));
            return;
        }
        MinecraftServer server = src.getServer();
        String ownerName = server.getProfileCache() != null
                ? server.getProfileCache().get(claim.owner).map(p -> p.getName()).orElse(claim.owner.toString())
                : claim.owner.toString();
        StringBuilder sb = new StringBuilder("\u00a7aПриват \u00a7f" + claim.name);
        sb.append("\n\u00a77 Владелец: \u00a7f").append(ownerName);
        sb.append("\n\u00a77 Измерение: \u00a7f").append(claim.dimension);
        sb.append("\n\u00a77 Границы: X:").append(claim.minX).append("..").append(claim.maxX)
          .append(" Z:").append(claim.minZ).append("..").append(claim.maxZ);
        if (claim.members.isEmpty()) {
            sb.append("\n\u00a77 Участников нет");
        } else {
            sb.append("\n\u00a77 Участники:");
            for (UUID m : claim.members) {
                String member = server.getProfileCache() != null
                        ? server.getProfileCache().get(m).map(p -> p.getName()).orElse(m.toString())
                        : m.toString();
                sb.append(" \u00a7f").append(member);
            }
        }
        src.sendSuccess(() -> Component.literal(sb.toString()), false);
    }
}
