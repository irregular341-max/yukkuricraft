package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

// The food stash of every nest in one dimension, saved with the world. It lives here rather than as items
// lying on the ground or in a block, so it works for carpets as well as the nest block, and nothing that
// clears or culls item entities can destroy it. Each nest has up to MAX_SLOTS stacks of at most MAX_STACK
// items each, found by its position.
// Read and written only on the server.
@SuppressWarnings("NullableProblems") // vanilla annotates its overrides
public class NestStash extends SavedData {
    private static final String DATA_NAME = "yukkuricraft_nest_stash";
    public static final int MAX_SLOTS = 9;   // storage slots in a nest (one row of a chest)
    public static final int MAX_STACK = 16;  // most items in one slot (less for items that stack lower)

    private final Map<Long, List<ItemStack>> stashes = new HashMap<>();
    // Nests someone has lived at, and for how many loaded ticks nobody has since (see NestUpkeep)
    private final Map<Long, Integer> idle = new HashMap<>();
    private final Set<Long> visited = new HashSet<>(); // lived in since the last sweep (not saved)

    public static NestStash get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(NestStash::new, NestStash::load, null), DATA_NAME);
    }

    // ---- Reading ----

    public int count(BlockPos nest) {
        List<ItemStack> list = stashes.get(nest.asLong());
        return list == null ? 0 : total(list);
    }

    // ---- Nests going empty ----

    // Someone lives at this nest (or was born there): start keeping an eye on it and note it's not empty
    public void markInhabited(BlockPos nest) {
        long key = nest.asLong();
        visited.add(key);
        if (!idle.containsKey(key)) {
            idle.put(key, 0);
            setDirty();
        }
    }

    public List<BlockPos> trackedNests() {
        List<BlockPos> found = new ArrayList<>();
        for (long key : idle.keySet()) {
            found.add(BlockPos.of(key));
        }
        return found;
    }

    // One sweep went by: how long has nobody lived here? Anyone seen since the last sweep resets it to 0.
    public int addIdle(BlockPos nest, int ticks) {
        long key = nest.asLong();
        int total = visited.remove(key) ? 0 : idle.getOrDefault(key, 0) + ticks;
        idle.put(key, total);
        setDirty();
        return total;
    }

    public void resetIdle(BlockPos nest) {
        idle.put(nest.asLong(), 0);
        setDirty();
    }

    public void untrack(BlockPos nest) {
        idle.remove(nest.asLong());
        visited.remove(nest.asLong());
        setDirty();
    }

    // Every nest that has something stashed
    public List<BlockPos> positions() {
        List<BlockPos> found = new ArrayList<>();
        for (Map.Entry<Long, List<ItemStack>> entry : stashes.entrySet()) {
            if (total(entry.getValue()) > 0) {
                found.add(BlockPos.of(entry.getKey()));
            }
        }
        return found;
    }

    // Adds up `value` over everything stashed here, without copying the stacks
    public int sum(BlockPos nest, ToIntFunction<ItemStack> value) {
        List<ItemStack> list = stashes.get(nest.asLong());
        int total = 0;
        if (list != null) {
            for (ItemStack stack : list) {
                total += value.applyAsInt(stack);
            }
        }
        return total;
    }

    public boolean hasAny(BlockPos nest) {
        return count(nest) > 0;
    }

    // A copy of what's stored here, for showing in a screen
    public List<ItemStack> snapshot(BlockPos nest) {
        List<ItemStack> copy = new ArrayList<>();
        List<ItemStack> list = stashes.get(nest.asLong());
        if (list != null) {
            for (ItemStack stack : list) {
                copy.add(stack.copy());
            }
        }
        return copy;
    }

    // Replaces what's stored here with this list (empty stacks dropped), after a player changed it in a screen
    public void replace(BlockPos nest, List<ItemStack> items) {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                list.add(stack.copy());
            }
        }
        if (list.isEmpty()) {
            stashes.remove(nest.asLong());
        } else {
            stashes.put(nest.asLong(), list);
        }
        setDirty();
    }

    // Is there something here that `ok` accepts?
    public boolean hasEatable(BlockPos nest, Predicate<ItemStack> ok) {
        List<ItemStack> list = stashes.get(nest.asLong());
        if (list != null) {
            for (ItemStack stack : list) {
                if (ok.test(stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---- Changing ----

    // Adds as much of the stack as fits (up to `capacity` items in total, MAX_SLOTS stacks). Returns what's left over.
    public ItemStack insert(BlockPos nest, ItemStack stack, int capacity) {
        ItemStack rest = stack.copy();
        List<ItemStack> list = stashes.computeIfAbsent(nest.asLong(), k -> new ArrayList<>());
        int room = capacity - total(list);
        int toMove = Math.clamp(room, 0, rest.getCount());
        int moved = 0;

        for (ItemStack slot : list) {
            if (toMove <= 0) {
                break;
            }
            if (ItemStack.isSameItemSameComponents(slot, rest) && slot.getCount() < stackLimit(slot)) {
                int n = Math.min(toMove, stackLimit(slot) - slot.getCount());
                slot.grow(n);
                toMove -= n;
                moved += n;
            }
        }
        while (toMove > 0 && list.size() < MAX_SLOTS) {
            int n = Math.min(toMove, stackLimit(rest));
            list.add(rest.copyWithCount(n));
            toMove -= n;
            moved += n;
        }

        if (moved > 0) {
            rest.shrink(moved);
            setDirty();
        }
        if (list.isEmpty()) {
            stashes.remove(nest.asLong());
        }
        return rest;
    }

    // Takes one item that `ok` accepts, preferring one that `preferred` also accepts. Empty if there's none.
    public ItemStack takeOne(BlockPos nest, Predicate<ItemStack> ok, Predicate<ItemStack> preferred) {
        List<ItemStack> list = stashes.get(nest.asLong());
        if (list == null) {
            return ItemStack.EMPTY;
        }
        ItemStack found = takeFrom(list, s -> ok.test(s) && preferred.test(s));
        if (found.isEmpty()) {
            found = takeFrom(list, ok);
        }
        if (!found.isEmpty()) {
            list.removeIf(ItemStack::isEmpty);
            if (list.isEmpty()) {
                stashes.remove(nest.asLong());
            }
            setDirty();
        }
        return found;
    }

    private static ItemStack takeFrom(List<ItemStack> list, Predicate<ItemStack> test) {
        for (ItemStack slot : list) {
            if (!slot.isEmpty() && test.test(slot)) {
                ItemStack one = slot.copyWithCount(1);
                slot.shrink(1);
                return one;
            }
        }
        return ItemStack.EMPTY;
    }

    // The nest is gone: everything in it falls out as ordinary items
    public void spill(ServerLevel level, BlockPos nest) {
        List<ItemStack> list = stashes.remove(nest.asLong());
        if (list == null) {
            return;
        }
        for (ItemStack stack : list) {
            if (!stack.isEmpty()) {
                Block.popResource(level, nest, stack);
            }
        }
        setDirty();
    }

    // How many of this item fit in one slot
    public static int stackLimit(ItemStack stack) {
        return Math.min(MAX_STACK, stack.getMaxStackSize());
    }

    private static int total(List<ItemStack> list) {
        int total = 0;
        for (ItemStack stack : list) {
            total += stack.getCount();
        }
        return total;
    }

    // ---- Saving ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag nests = new ListTag();
        for (Map.Entry<Long, List<ItemStack>> entry : stashes.entrySet()) {
            CompoundTag nestTag = new CompoundTag();
            nestTag.putLong("Pos", entry.getKey());
            ListTag items = new ListTag();
            for (ItemStack stack : entry.getValue()) {
                if (!stack.isEmpty()) {
                    items.add(stack.save(registries));
                }
            }
            nestTag.put("Items", items);
            nests.add(nestTag);
        }
        tag.put("Nests", nests);
        ListTag idleList = new ListTag();
        for (Map.Entry<Long, Integer> entry : idle.entrySet()) {
            CompoundTag idleTag = new CompoundTag();
            idleTag.putLong("Pos", entry.getKey());
            idleTag.putInt("Ticks", entry.getValue());
            idleList.add(idleTag);
        }
        tag.put("Idle", idleList);
        return tag;
    }

    public static NestStash load(CompoundTag tag, HolderLookup.Provider registries) {
        NestStash data = new NestStash();
        ListTag nests = tag.getList("Nests", Tag.TAG_COMPOUND);
        for (int i = 0; i < nests.size(); i++) {
            CompoundTag nestTag = nests.getCompound(i);
            List<ItemStack> list = new ArrayList<>();
            ListTag items = nestTag.getList("Items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) {
                ItemStack.parse(registries, items.getCompound(j)).ifPresent(list::add);
            }
            if (!list.isEmpty()) {
                data.stashes.put(nestTag.getLong("Pos"), list);
            }
        }
        ListTag idleList = tag.getList("Idle", Tag.TAG_COMPOUND);
        for (int i = 0; i < idleList.size(); i++) {
            CompoundTag idleTag = idleList.getCompound(i);
            data.idle.put(idleTag.getLong("Pos"), idleTag.getInt("Ticks"));
        }
        return data;
    }
}
