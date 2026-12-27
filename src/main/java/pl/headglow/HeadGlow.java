package pl.headglow;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HeadGlow implements ClientModInitializer {
    private static final int CHUNK_RADIUS = 4;
    private final List<BlockPos> heads = new ArrayList<>();
    private final Set<BlockPos> clicked = new HashSet<>();
    private World lastWorld;
    private int ticks;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::scan);
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> render());

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            mark(world, hit.getBlockPos());
            return ActionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> {
            mark(world, pos);
            return ActionResult.PASS;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            heads.clear();
            clicked.clear();
        });
    }

    private static boolean isHead(BlockState state) {
        return state.isOf(Blocks.PLAYER_HEAD) || state.isOf(Blocks.PLAYER_WALL_HEAD);
    }

    private void mark(World world, BlockPos pos) {
        if (world.isClient() && isHead(world.getBlockState(pos))) {
            clicked.add(pos.toImmutable());
        }
    }

    private void scan(MinecraftClient client) {
        if (client.world == null || client.player == null) return;
        if (client.world != lastWorld) {
            lastWorld = client.world;
            heads.clear();
            clicked.clear();
        }
        if (ticks++ % 10 != 0) return;

        heads.clear();
        ChunkPos center = client.player.getChunkPos();
        for (int x = -CHUNK_RADIUS; x <= CHUNK_RADIUS; x++) {
            for (int z = -CHUNK_RADIUS; z <= CHUNK_RADIUS; z++) {
                WorldChunk chunk = client.world.getChunkManager()
                        .getWorldChunk(center.x + x, center.z + z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (isHead(be.getCachedState())) heads.add(be.getPos().toImmutable());
                }
            }
        }
    }

    private void render() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;

        for (BlockPos pos : heads) {
            BlockState state = client.world.getBlockState(pos);
            if (!isHead(state)) continue;

            Box box = state.getOutlineShape(client.world, pos).getBoundingBox()
                    .offset(pos).expand(0.01);
            boolean red = clicked.contains(pos);
            int stroke = red ? 0xFFFF0000 : 0xFF00FF00;
            int fill = red ? 0x66FF0000 : 0x6600FF00;

            GizmoDrawing.box(box, DrawStyle.filledAndStroked(stroke, 2.0f, fill)).ignoreOcclusion();
        }
    }
}
