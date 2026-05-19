package interfaces;

/** Marker contract for objects that can serialize themselves to bytes for disk persistence. */
public interface DbElement {
    /** Returns a byte representation of this element suitable for writing to a .tbl file. */
    byte[] serialize();
}
