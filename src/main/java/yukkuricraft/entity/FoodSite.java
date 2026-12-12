package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

// A place where a Yukkuri found food, and how well coming back there has gone. Players see these as
// "Mr. Hunting Grounds" (on the gohei). A Yukkuri's own nest and stash never count as one.
// Finding food here again adds a win and wipes the failures; arriving and finding nothing adds a failure.
public final class FoodSite {
    public final BlockPos pos;
    public int wins;
    public int fails;
    public long lastVisit;     // game time of the last trip here
    public long depletedUntil; // after coming up empty, it's left alone until this game time

    public FoodSite(BlockPos pos) {
        this.pos = pos;
    }

    public FoodSite copy() {
        FoodSite copy = new FoodSite(this.pos);
        copy.wins = this.wins;
        copy.fails = this.fails;
        copy.lastVisit = this.lastVisit;
        copy.depletedUntil = this.depletedUntil;
        return copy;
    }

    // Higher is better: a rich, reliable site outranks one that has let it down
    public double quality() {
        return this.wins - this.fails * 2.0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("X", this.pos.getX());
        tag.putInt("Y", this.pos.getY());
        tag.putInt("Z", this.pos.getZ());
        tag.putInt("Wins", this.wins);
        tag.putInt("Fails", this.fails);
        tag.putLong("Visit", this.lastVisit);
        tag.putLong("Depleted", this.depletedUntil);
        return tag;
    }

    public static FoodSite load(CompoundTag tag) {
        FoodSite site = new FoodSite(new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")));
        site.wins = tag.getInt("Wins");
        site.fails = tag.getInt("Fails");
        site.lastVisit = tag.getLong("Visit");
        site.depletedUntil = tag.getLong("Depleted");
        return site;
    }
}
