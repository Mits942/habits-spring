package hu.ftec.habits.habit;

/**
 * A szokás céljának típusa. Ebből következik a teljesítés számítási szabálya is (a {@code stats} modulban).
 */
public enum GoalType {

    /** Igen/nem szokás: az adott napon megtörtént-e. A célérték automatikusan 1. */
    IGEN_NEM,

    /** Mennyiségi szokás alsó korláttal: a napi összeg legalább a célérték. */
    MINIMUM,

    /** Mennyiségi szokás felső korláttal: a napi összeg legfeljebb a célérték. */
    MAXIMUM;

    /**
     * @return {@code true}, ha a típushoz mértékegység és célérték tartozik
     */
    public boolean isQuantitative() {
        return this != IGEN_NEM;
    }
}
