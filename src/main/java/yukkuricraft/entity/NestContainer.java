package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

// What a player sees when they open a nest with the gohei: the nest's stash as one row of nine slots.
// Every change is written straight back to NestStash, so the Yukkuri see it too.
public class NestContainer extends SimpleContainer {
    private final ServerLevel level;
    private final BlockPos nest;
    private boolean loading;

    public NestContainer(ServerLevel level, BlockPos nest) {
        super(NestStash.MAX_SLOTS);
        this.level = level;
        this.nest = nest;
        this.loading = true; // setItem below calls setChanged, which must not write back yet

        // Stash saved by an earlier version may have bigger stacks or more of them than a nest holds now:
        // split it up, and whatever doesn't fit in the slots falls out at the nest
        List<ItemStack> parts = new ArrayList<>();
        for (ItemStack stored : NestStash.get(level).snapshot(nest)) {
            ItemStack rest = stored.copy();
            while (!rest.isEmpty()) {
                int n = Math.min(rest.getCount(), NestStash.stackLimit(rest));
                parts.add(rest.split(n));
            }
        }
        for (int i = 0; i < parts.size(); i++) {
            if (i < NestStash.MAX_SLOTS) {
                this.setItem(i, parts.get(i));
            } else {
                Block.popResource(level, nest, parts.get(i));
            }
        }
        this.loading = false;
        this.save(); // writes back the tidied-up contents
    }

    // No more than a nest slot holds
    @Override
    public int getMaxStackSize() {
        return NestStash.MAX_STACK;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (!this.loading) {
            this.save();
        }
    }

    private void save() {
        List<ItemStack> contents = new ArrayList<>();
        for (int i = 0; i < this.getContainerSize(); i++) {
            contents.add(this.getItem(i));
        }
        NestStash.get(this.level).replace(this.nest, contents);
    }
}
