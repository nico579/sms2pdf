package com.nico.sms2pdf.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AddressKeyTest {

    @Test
    public void sameFrenchNumberInThreeFormatsHasOneKey() {
        String international = AddressKey.groupKey("+33 6 12 34 56 78");
        String national = AddressKey.groupKey("0612345678");
        String spaced = AddressKey.groupKey("06 12 34 56 78");

        assertEquals("612345678", international);
        assertEquals(international, national);
        assertEquals(international, spaced);
    }

    @Test
    public void shortCodeIsKeptEntirely() {
        assertEquals("36123", AddressKey.groupKey("36123"));
    }

    @Test
    public void distinctTenDigitNumbersAreNotMerged() {
        assertEquals("4155552671", AddressKey.groupKey("4155552671"));
        assertEquals("5155552671", AddressKey.groupKey("5155552671"));
        assertFalse(AddressKey.groupKey("4155552671").equals(AddressKey.groupKey("5155552671")));
    }

    @Test
    public void alphanumericSenderIsLowercased() {
        assertEquals("orange", AddressKey.groupKey(" Orange "));
    }

    @Test
    public void digitsIgnoresSeparators() {
        assertEquals("33612345678", AddressKey.digits("+33 (6) 12-34-56-78"));
        assertEquals("", AddressKey.digits(null));
    }

    @Test
    public void digitsContainFindsPartialNumber() {
        assertTrue(AddressKey.digitsContain("+33 6 12 34 56 78", "6123"));
        assertFalse(AddressKey.digitsContain("+33 6 12 34 56 78", "9999"));
        assertFalse(AddressKey.digitsContain("+33 6 12 34 56 78", ""));
    }
}
