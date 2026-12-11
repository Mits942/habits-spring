package hu.ftec.habits.tracking;

/**
 * Előre megadott időszak a Ma / Napló képernyőhöz, a felhasználó szerinti „ma”-val bezárólag.
 */
public enum EntryRange {

    /** Csak a mai nap. */
    TODAY(1),

    /** Az utolsó 7 nap. */
    WEEK(7),

    /** Az utolsó 30 nap. */
    MONTH(30);

    private final int days;

    EntryRange(int days) {
        this.days = days;
    }

    /**
     * @return az időszak hossza napokban (a mai nappal együtt)
     */
    public int days() {
        return days;
    }
}
