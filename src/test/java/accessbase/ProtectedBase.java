package accessbase;
public class ProtectedBase {
    protected final long value = Long.parseLong("1");
    public long read() { return value; }
}
