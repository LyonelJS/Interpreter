/** Carries a function's return value out of nested blocks to the call (no stack trace, for speed). */
public class Return extends RuntimeException {
    public final Object value;

    public Return(Object value) {
        super(null, null, false, false);
        this.value = value;
    }
}
