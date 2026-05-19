package types;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DataTypeTest {

    // ---------------------------------------------------------------- IntegerType
    @Test void integerValidates() {
        var t = new IntegerType();
        assertTrue(t.validate(42));
        assertTrue(t.validate("42"));
        assertTrue(t.validate("-7"));
        assertFalse(t.validate("hello"));
        assertFalse(t.validate("3.14"));
    }

    @Test void integerParses() {
        var t = new IntegerType();
        assertEquals(42, t.parse("42"));
        assertEquals(-7, t.parse(" -7 "));
        assertThrows(NumberFormatException.class, () -> t.parse("abc"));
    }

    @Test void integerTypeName() {
        assertEquals("INT", new IntegerType().typeName());
    }

    // ---------------------------------------------------------------- StringType
    @Test void stringValidates() {
        var t = new StringType(10);
        assertTrue(t.validate("hello"));
        assertFalse(t.validate("this is way too long for ten chars"));
    }

    @Test void stringParsesQuotedAndUnquoted() {
        var t = new StringType(255);
        assertEquals("John", t.parse("'John'"));
        assertEquals("John", t.parse("John"));
    }

    @Test void stringTypeName() {
        assertEquals("VARCHAR(100)", new StringType(100).typeName());
    }

    // ---------------------------------------------------------------- BooleanType
    @Test void booleanValidates() {
        var t = new BooleanType();
        assertTrue(t.validate(true));
        assertTrue(t.validate("true"));
        assertTrue(t.validate("false"));
        assertTrue(t.validate("1"));
        assertTrue(t.validate("0"));
        assertFalse(t.validate("yes"));
    }

    @Test void booleanParses() {
        var t = new BooleanType();
        assertEquals(true,  t.parse("true"));
        assertEquals(true,  t.parse("1"));
        assertEquals(false, t.parse("false"));
        assertEquals(false, t.parse("0"));
    }

    // ---------------------------------------------------------------- DoubleType
    @Test void doubleValidates() {
        var t = new DoubleType();
        assertTrue(t.validate(3.14));
        assertTrue(t.validate(42));
        assertTrue(t.validate("3.14"));
        assertTrue(t.validate("-0.5"));
        assertFalse(t.validate("abc"));
    }

    @Test void doubleParses() {
        var t = new DoubleType();
        assertEquals(3.14,  (Double) t.parse("3.14"),  0.0001);
        assertEquals(-0.5,  (Double) t.parse("-0.5"),  0.0001);
    }

    @Test void doubleTypeName() {
        assertEquals("FLOAT", new DoubleType().typeName());
    }

    // ---------------------------------------------------------------- DataTypeRegistry
    @Test void registryRoundTrips() {
        assertInstanceOf(IntegerType.class, DataTypeRegistry.fromTypeName("INT"));
        assertInstanceOf(BooleanType.class, DataTypeRegistry.fromTypeName("BOOLEAN"));
        assertInstanceOf(DoubleType.class,  DataTypeRegistry.fromTypeName("FLOAT"));
        assertInstanceOf(StringType.class,  DataTypeRegistry.fromTypeName("VARCHAR(255)"));
        assertInstanceOf(StringType.class,  DataTypeRegistry.fromTypeName("VARCHAR(50)"));
    }
}
