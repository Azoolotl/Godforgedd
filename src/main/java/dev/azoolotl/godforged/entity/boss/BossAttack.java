package dev.azoolotl.godforged.entity.boss;

/** One boss ability. Instances belong to a single boss, so they may keep per-cast state. */
public abstract class BossAttack {
    public static final int BASIC = 1, PULSE = 2, ORBS = 3, SEAL = 4, PROTECTION = 5, FRACTURE = 6, ECHOES = 7,
            COLLAPSE = 8, CORE = 9, SIXFOLD = 10, REFORGING = 11, JUDGMENT = 12, FINAL = 13;

    public final int id;
    public final String name;
    private final int minPhase, maxPhase, weight, cooldown, recovery;

    protected BossAttack(int id, String name, int minPhase, int maxPhase, int weight, int cooldown, int recovery) {
        this.id = id;
        this.name = name;
        this.minPhase = minPhase;
        this.maxPhase = maxPhase;
        this.weight = weight;
        this.cooldown = cooldown;
        this.recovery = recovery;
    }

    public boolean allowedIn(int phase) {
        return phase >= minPhase && phase <= maxPhase;
    }

    public int cooldown() {
        return cooldown;
    }

    public int recovery() {
        return recovery;
    }

    /** Contextual weight (0 = not usable right now). */
    public int weight(ForgemasterEntity b) {
        return weight;
    }

    /** Called once when the attack starts. */
    public abstract void begin(ForgemasterEntity b);

    /** Called every tick while active. @return true when finished. */
    public abstract boolean tick(ForgemasterEntity b, int t);

    /** Called when the attack ends or is interrupted (phase change, death, despawn). */
    public void end(ForgemasterEntity b) {}
}
