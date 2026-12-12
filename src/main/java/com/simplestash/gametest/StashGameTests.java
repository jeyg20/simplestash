package com.simplestash.gametest;

import com.simplestash.SimpleStash;
import com.simplestash.StashLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Run with: ./gradlew runGameTestServer (not part of the published jar). */
@GameTestHolder(SimpleStash.MODID)
@PrefixGameTestTemplate(false)
public class StashGameTests {
    private static final String T = "empty";

    private static ServerPlayer player(GameTestHelper h) {
        // Forge 47's makeMockServerPlayerInLevel has no netty channel and throws on join; give the connection an embedded one.
        net.minecraft.server.MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "stash-test"));
        net.minecraft.network.Connection conn = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(conn);
        server.getPlayerList().placeNewPlayer(conn, p);
        BlockPos at = h.absolutePos(new BlockPos(5, 1, 5));
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        p.getInventory().clearContent();
        return p;
    }

    private static Container chest(GameTestHelper h, int x, int y, int z) {
        BlockPos rel = new BlockPos(x, y, z);
        h.setBlock(rel, Blocks.CHEST);
        return (Container) h.getBlockEntity(rel);
    }

    private static int count(Container c, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    @GameTest(template = T)
    public static void movesOnlyMatching(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container c = chest(h, 2, 1, 2);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 40));
        p.getInventory().setItem(11, new ItemStack(Items.DIRT, 10));
        int moved = StashLogic.run(p);
        h.assertTrue(moved == 40, "moved 40, was " + moved);
        h.assertTrue(count(c, Items.COBBLESTONE) == 41, "chest has 41 cobble, has " + count(c, Items.COBBLESTONE));
        h.assertTrue(count(c, Items.DIRT) == 0, "dirt must not move");
        h.assertTrue(p.getInventory().getItem(11).getCount() == 10, "dirt stays in inventory");
        h.succeed();
    }

    @GameTest(template = T)
    public static void hotbarArmourAndToolsStay(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container c = chest(h, 2, 1, 2);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        c.setItem(1, new ItemStack(Items.IRON_PICKAXE, 1));
        p.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 10));        // hotbar
        p.getInventory().setItem(12, new ItemStack(Items.IRON_PICKAXE, 1));      // tool in main inventory
        p.getInventory().armor.set(3, new ItemStack(Items.COBBLESTONE, 5));       // not realistic, but must not move
        p.getInventory().offhand.set(0, new ItemStack(Items.COBBLESTONE, 7));
        int moved = StashLogic.run(p);
        h.assertTrue(moved == 0, "nothing should move, moved " + moved);
        h.assertTrue(p.getInventory().getItem(0).getCount() == 10, "hotbar untouched");
        h.assertTrue(!p.getInventory().getItem(12).isEmpty(), "pickaxe untouched");
        h.assertTrue(!p.getInventory().offhand.get(0).isEmpty(), "offhand untouched");
        h.succeed();
    }

    @GameTest(template = T)
    public static void fullContainerKeepsLeftovers(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container c = chest(h, 2, 1, 2);
        for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, new ItemStack(Items.COBBLESTONE, 63));
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 64));
        int moved = StashLogic.run(p);
        // 27 slots x 1 free = 27 items fit
        h.assertTrue(moved == 27, "moved 27, was " + moved);
        h.assertTrue(p.getInventory().getItem(10).getCount() == 64 - 27, "leftover stays: " + p.getInventory().getItem(10).getCount());
        h.assertTrue(count(c, Items.COBBLESTONE) + p.getInventory().getItem(10).getCount() == 27 * 63 + 64, "item count conserved");
        h.succeed();
    }

    @GameTest(template = T)
    public static void doubleChestNoDuplication(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(3, 1, 2);
        BlockState left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT).setValue(ChestBlock.FACING, Direction.SOUTH);
        BlockState right = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT).setValue(ChestBlock.FACING, Direction.SOUTH);
        h.setBlock(a, right);
        h.setBlock(b, left);
        Container ca = (Container) h.getBlockEntity(a), cb = (Container) h.getBlockEntity(b);
        ca.setItem(0, new ItemStack(Items.IRON_INGOT, 1));
        p.getInventory().setItem(10, new ItemStack(Items.IRON_INGOT, 64));
        p.getInventory().setItem(11, new ItemStack(Items.IRON_INGOT, 64));
        int moved = StashLogic.run(p);
        int inChests = count(ca, Items.IRON_INGOT) + count(cb, Items.IRON_INGOT);
        h.assertTrue(moved == 128, "moved 128, was " + moved);
        h.assertTrue(inChests == 129, "129 ingots in the double chest (halves share one inventory), found " + inChests + " (counted via both halves)");
        h.succeed();
    }

    @GameTest(template = T)
    public static void machinesAreNotTargets(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.setBlock(new BlockPos(2, 1, 2), Blocks.FURNACE);
        h.setBlock(new BlockPos(3, 1, 2), Blocks.HOPPER);
        h.setBlock(new BlockPos(4, 1, 2), Blocks.DISPENSER);
        ((Container) h.getBlockEntity(new BlockPos(2, 1, 2))).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        ((Container) h.getBlockEntity(new BlockPos(3, 1, 2))).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        ((Container) h.getBlockEntity(new BlockPos(4, 1, 2))).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 10));
        int moved = StashLogic.run(p);
        h.assertTrue(moved == 0, "furnace/hopper/dispenser must not receive items, moved " + moved);
        h.succeed();
    }

    @GameTest(template = T)
    public static void barrelAndShulkerWork(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.setBlock(new BlockPos(2, 1, 2), Blocks.BARREL);
        h.setBlock(new BlockPos(3, 1, 2), Blocks.SHULKER_BOX);
        Container barrel = (Container) h.getBlockEntity(new BlockPos(2, 1, 2));
        Container shulker = (Container) h.getBlockEntity(new BlockPos(3, 1, 2));
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        shulker.setItem(0, new ItemStack(Items.DIRT, 1));
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 5));
        p.getInventory().setItem(11, new ItemStack(Items.DIRT, 5));
        int moved = StashLogic.run(p);
        h.assertTrue(moved == 10, "moved 10, was " + moved);
        h.assertTrue(count(barrel, Items.COBBLESTONE) == 6 && count(shulker, Items.DIRT) == 6, "barrel and shulker got their items");
        h.succeed();
    }

    @GameTest(template = T)
    public static void lootAndLockedChestsSkipped(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos loot = new BlockPos(2, 1, 2), locked = new BlockPos(3, 1, 2);
        h.setBlock(loot, Blocks.CHEST);
        h.setBlock(locked, Blocks.CHEST);
        BlockEntity lootBe = h.getBlockEntity(loot);
        CompoundTag t = lootBe.saveWithFullMetadata();
        t.putString("LootTable", "minecraft:chests/simple_dungeon");
        lootBe.load(t);
        Container lc = (Container) h.getBlockEntity(locked);
        lc.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        BlockEntity lockedBe = h.getBlockEntity(locked);
        CompoundTag t2 = lockedBe.saveWithFullMetadata();
        t2.putString("Lock", "secret");
        lockedBe.load(t2);
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 5));
        int moved = StashLogic.run(p);
        h.assertTrue(moved == 0, "loot chest and locked chest must be skipped, moved " + moved);
        h.succeed();
    }

    /** A claim mod vetoes right-clicks by cancelling RightClickBlock; the stash must respect that. */
    public static final class Claim {
        public BlockPos claimed;
        @SubscribeEvent
        public void onClick(PlayerInteractEvent.RightClickBlock e) { if (e.getPos().equals(claimed)) e.setCanceled(true); }
    }

    @GameTest(template = T)
    public static void claimedContainerSkipped(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container free = chest(h, 2, 1, 2), claimed = chest(h, 3, 1, 2);
        free.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        claimed.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        Claim claim = new Claim();
        claim.claimed = h.absolutePos(new BlockPos(3, 1, 2));
        MinecraftForge.EVENT_BUS.register(claim);
        try {
            p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 5));
            int moved = StashLogic.run(p);
            h.assertTrue(moved == 5, "moved 5, was " + moved);
            h.assertTrue(count(claimed, Items.COBBLESTONE) == 1, "claimed chest untouched");
            h.assertTrue(count(free, Items.COBBLESTONE) == 6, "free chest got items");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(claim);
        }
        h.succeed();
    }

    @GameTest(template = T)
    public static void wandStashesAndCancelsOpening(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container c = chest(h, 2, 1, 2);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        ItemStack wand = new ItemStack(Items.STICK);
        wand.setHoverName(Component.literal("Stash"));
        p.setItemInHand(InteractionHand.MAIN_HAND, wand);
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 9));
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        PlayerInteractEvent.RightClickBlock ev = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        MinecraftForge.EVENT_BUS.post(ev);
        h.assertTrue(ev.isCanceled(), "wand click is cancelled so the chest does not open");
        h.assertTrue(count(c, Items.COBBLESTONE) == 10, "wand stashed 9 cobble, chest has " + count(c, Items.COBBLESTONE));
        h.succeed();
    }

    @GameTest(template = T)
    public static void plainStickDoesNothing(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container c = chest(h, 2, 1, 2);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 9));
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        PlayerInteractEvent.RightClickBlock ev = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        MinecraftForge.EVENT_BUS.post(ev);
        h.assertTrue(!ev.isCanceled(), "an unnamed stick must not be touched");
        h.assertTrue(count(c, Items.COBBLESTONE) == 1, "nothing moved");
        h.succeed();
    }
}
