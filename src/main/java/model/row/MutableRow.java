package model.row;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A Row whose column values can be changed after creation, used for INSERT and UPDATE operations. */
public class MutableRow extends Row {

    /** Creates a mutable row with a defensive copy of the given values map. */
    public MutableRow(Map<String, Object> values, UUID rowId) {
        super(new HashMap<>(values), rowId);
    }

    /** Sets the value of the given column. */
    public void setValue(String col, Object value) {
        this.putValue(col, value);
    }
}
