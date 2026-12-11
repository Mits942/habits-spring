package hu.ftec.habits.habit;

/**
 * A szokáslista szűrési feltételei.
 *
 * @param status   aktív, archivált vagy mind; ha nincs megadva, {@link HabitStatus#ACTIVE}
 * @param query    névrészlet (kis- és nagybetűtől függetlenül); üres vagy {@code null} = nincs szűrés
 * @param goalType csak az adott céltípusú szokások; {@code null} = mind
 */
public record HabitFilter(HabitStatus status, String query, GoalType goalType) {

    public HabitFilter {
        status = status == null ? HabitStatus.ACTIVE : status;
        query = query == null ? "" : query.strip();
    }

    /**
     * @return szűrő az összes aktív szokásra
     */
    public static HabitFilter activeHabits() {
        return new HabitFilter(HabitStatus.ACTIVE, null, null);
    }
}
