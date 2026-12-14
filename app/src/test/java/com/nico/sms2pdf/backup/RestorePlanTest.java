package com.nico.sms2pdf.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.nico.sms2pdf.data.SmsRecord;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class RestorePlanTest {

    @Test
    public void insertsEverythingOnEmptyDevice() {
        RestorePlan.Plan plan = RestorePlan.build(Arrays.asList(
                SmsRecord.sms(1L, 1L, "+33612345678", "Bonjour", 1000L, SmsRecord.TYPE_INBOX),
                SmsRecord.sms(2L, 1L, "+33612345678", "Salut", 2000L, SmsRecord.TYPE_SENT)
        ), Collections.emptyList());

        assertEquals(2, plan.inserts.size());
        assertEquals(2, plan.smsTotal);
        assertEquals(0, plan.duplicates);
        assertEquals(0, plan.mmsSkipped);
    }

    @Test
    public void skipsNumbersAlreadyPresentWhateverTheSpelling() {
        List<SmsRecord> existing = Collections.singletonList(
                SmsRecord.sms(9L, 9L, "0612345678", "Bonjour", 1000L, SmsRecord.TYPE_INBOX));

        RestorePlan.Plan plan = RestorePlan.build(Collections.singletonList(
                SmsRecord.sms(1L, 1L, "+33 6 12 34 56 78", "Bonjour", 1000L,
                        SmsRecord.TYPE_INBOX)), existing);

        assertTrue(plan.inserts.isEmpty());
        assertEquals(1, plan.duplicates);
        assertEquals(1, plan.smsTotal);
    }

    @Test
    public void treatsOutgoingTypesAsEquivalent() {
        List<SmsRecord> existing = Collections.singletonList(
                SmsRecord.sms(9L, 9L, "0612345678", "Salut", 1000L, SmsRecord.TYPE_OUTBOX));

        RestorePlan.Plan plan = RestorePlan.build(Collections.singletonList(
                SmsRecord.sms(1L, 1L, "0612345678", "Salut", 1000L, SmsRecord.TYPE_SENT)), existing);

        assertTrue(plan.inserts.isEmpty());
        assertEquals(1, plan.duplicates);
    }

    @Test
    public void keepsMessagesThatDifferByTextOrDate() {
        List<SmsRecord> existing = Arrays.asList(
                SmsRecord.sms(9L, 9L, "0612345678", "Bonjour", 1000L, SmsRecord.TYPE_INBOX),
                SmsRecord.sms(10L, 9L, "0612345678", "Salut", 2000L, SmsRecord.TYPE_SENT));

        RestorePlan.Plan plan = RestorePlan.build(Arrays.asList(
                SmsRecord.sms(1L, 1L, "0612345678", "Bonjour", 1000L, SmsRecord.TYPE_INBOX),
                SmsRecord.sms(2L, 1L, "0612345678", "Salut", 1000L, SmsRecord.TYPE_SENT),
                SmsRecord.sms(3L, 1L, "0612345678", "Salut", 2000L, SmsRecord.TYPE_SENT),
                SmsRecord.sms(4L, 1L, "0612345678", "Autre", 3000L, SmsRecord.TYPE_INBOX)
        ), existing);

        assertEquals(2, plan.inserts.size());
        assertEquals(2, plan.duplicates);
    }

    @Test
    public void ignoresMmsAndDrafts() {
        RestorePlan.Plan plan = RestorePlan.build(Arrays.asList(
                SmsRecord.mms(1L, 1L, "0612345678", "Photo", 1000L, SmsRecord.TYPE_INBOX, 1, 1),
                SmsRecord.sms(2L, 1L, "0612345678", "brouillon", 2000L, SmsRecord.TYPE_DRAFT),
                SmsRecord.sms(3L, 1L, "0612345678", "vrai", 3000L, SmsRecord.TYPE_INBOX)
        ), Collections.emptyList());

        assertEquals(1, plan.inserts.size());
        assertEquals("vrai", plan.inserts.get(0).body);
        assertEquals(1, plan.mmsSkipped);
        assertEquals(1, plan.smsTotal);
    }

    @Test
    public void countsRepeatedArchiveEntriesOnce() {
        List<SmsRecord> archive = Arrays.asList(
                SmsRecord.sms(1L, 1L, "0612345678", "Bonjour", 1000L, SmsRecord.TYPE_INBOX),
                SmsRecord.sms(2L, 2L, "+33612345678", "Bonjour", 1000L, SmsRecord.TYPE_INBOX));

        RestorePlan.Plan plan = RestorePlan.build(archive, Collections.emptyList());

        assertEquals(1, plan.inserts.size());
        assertEquals(1, plan.duplicates);
    }
}
