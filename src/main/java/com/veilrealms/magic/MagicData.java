package com.veilrealms.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's magic state. Immutable: every change creates a new record that is stored and synced.
 *
 * @param loadouts  always {@link #LOADOUTS} lists of {@link #SLOTS} slots
 * @param cooldowns game time at which each spell can be cast again
 * @param xp        experience with each spell, see {@link Mastery}
 * @param ranks     the number of each spell's rank
 */
public record MagicData(float mana, List<Spell> known, List<List<Optional<Spell>>> loadouts, int loadout, int slot, Map<Spell, Long> cooldowns, Map<Spell, Integer> xp, Map<Spell, Integer> ranks) {
    public static final int LOADOUTS = 3, SLOTS = 4;
    public static final MagicData DEFAULT = new MagicData(100, List.of(Spell.MOON_BOLT), List.of(), 0, 0, Map.of(), Map.of(), Map.of());

    /** An empty slot is saved as an empty name; so is a spell that no longer exists. */
    private static final Codec<Optional<Spell>> SLOT_CODEC = Codec.STRING.xmap(Spell::byName, s -> s.map(Spell::getSerializedName).orElse(""));

    public static final Codec<MagicData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("mana").forGetter(MagicData::mana),
            Spell.CODEC.listOf().fieldOf("known").forGetter(MagicData::known),
            SLOT_CODEC.listOf().listOf().optionalFieldOf("loadouts", List.of()).forGetter(MagicData::loadouts),
            Codec.INT.optionalFieldOf("loadout", 0).forGetter(MagicData::loadout),
            Codec.INT.optionalFieldOf("slot", 0).forGetter(MagicData::slot),
            Codec.unboundedMap(Spell.CODEC, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(MagicData::cooldowns),
            Codec.unboundedMap(Spell.CODEC, Codec.INT).optionalFieldOf("mastery", Map.of()).forGetter(MagicData::xp),
            Codec.unboundedMap(Spell.CODEC, Codec.INT).optionalFieldOf("ranks", Map.of()).forGetter(MagicData::ranks)
    ).apply(i, MagicData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MagicData> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public MagicData {
        // worlds from before 0.4.0 have no loadouts: put the known spells into the first one
        if (loadouts.isEmpty()) loadouts = List.of(known.stream().limit(SLOTS).map(Optional::of).toList());
        List<List<Optional<Spell>>> all = new ArrayList<>();
        for (int l = 0; l < LOADOUTS; l++) {
            List<Optional<Spell>> row = new ArrayList<>(l < loadouts.size() ? loadouts.get(l) : List.of());
            while (row.size() < SLOTS) row.add(Optional.empty());
            all.add(List.copyOf(row.subList(0, SLOTS)));
        }
        loadouts = List.copyOf(all);
        loadout = Math.floorMod(loadout, LOADOUTS);
        slot = Math.floorMod(slot, SLOTS);
    }

    public List<Optional<Spell>> slots() {
        return loadouts.get(loadout);
    }

    public Optional<Spell> selected() {
        return slots().get(slot);
    }

    public MagicData withMana(float value) {
        return new MagicData(value, known, loadouts, loadout, slot, cooldowns, xp, ranks);
    }

    public MagicData withSlot(int value) {
        return new MagicData(mana, known, loadouts, loadout, value, cooldowns, xp, ranks);
    }

    public MagicData withLoadout(int value) {
        return new MagicData(mana, known, loadouts, value, slot, cooldowns, xp, ranks);
    }

    /** Selects the next slot that holds a spell. */
    public MagicData next() {
        for (int i = 1; i < SLOTS; i++) if (slots().get((slot + i) % SLOTS).isPresent()) return withSlot(slot + i);
        return this;
    }

    /** Also puts the spell into the first free slot, so it can be used right away. */
    public MagicData learn(Spell spell) {
        if (known.contains(spell)) return this;
        List<Spell> list = new ArrayList<>(known);
        list.add(spell);
        MagicData data = new MagicData(mana, List.copyOf(list), loadouts, loadout, slot, cooldowns, xp, ranks);
        int free = data.slots().indexOf(Optional.<Spell>empty());
        return free < 0 ? data : data.assign(free, Optional.of(spell));
    }

    /** Puts a known spell into a slot of the active loadout, or empties it. A spell already in another slot trades places. */
    public MagicData assign(int index, Optional<Spell> spell) {
        if (index < 0 || index >= SLOTS || spell.isPresent() && !known.contains(spell.get())) return this;
        List<Optional<Spell>> row = new ArrayList<>(slots());
        int old = spell.isPresent() ? row.indexOf(spell) : -1;
        if (old >= 0) row.set(old, row.get(index));
        row.set(index, spell);
        List<List<Optional<Spell>>> all = new ArrayList<>(loadouts);
        all.set(loadout, row);
        return new MagicData(mana, known, all, loadout, slot, cooldowns, xp, ranks);
    }

    /** Ticks until the spell can be cast again. */
    public int cooldown(Spell spell, long gameTime) {
        long left = cooldowns.getOrDefault(spell, 0L) - gameTime;
        return left <= 0 || left > spell.cooldown ? 0 : (int) left; // more than its full cooldown: the clock was set back
    }

    public MagicData withCooldown(Spell spell, long gameTime) {
        return withCooldown(spell, gameTime, spell.cooldown);
    }

    public MagicData withCooldown(Spell spell, long gameTime, int ticks) {
        Map<Spell, Long> map = new HashMap<>(cooldowns);
        map.values().removeIf(end -> end <= gameTime);
        map.put(spell, gameTime + ticks);
        return new MagicData(mana, known, loadouts, loadout, slot, Map.copyOf(map), xp, ranks);
    }

    public int xp(Spell spell) {
        return xp.getOrDefault(spell, 0);
    }

    public MagicData withXp(Spell spell, int value) {
        Map<Spell, Integer> map = new HashMap<>(xp);
        map.put(spell, value);
        return new MagicData(mana, known, loadouts, loadout, slot, cooldowns, Map.copyOf(map), ranks);
    }

    public int rank(Spell spell) {
        return ranks.getOrDefault(spell, 0);
    }

    public MagicData withRank(Spell spell, int value) {
        Map<Spell, Integer> map = new HashMap<>(ranks);
        map.put(spell, value);
        return new MagicData(mana, known, loadouts, loadout, slot, cooldowns, xp, Map.copyOf(map));
    }
}
