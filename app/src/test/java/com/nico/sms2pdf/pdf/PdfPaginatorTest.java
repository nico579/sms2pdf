package com.nico.sms2pdf.pdf;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;

public class PdfPaginatorTest {

    @Test
    public void splitsWhenPageIsFull() {
        float[] heights = {100f, 100f, 100f};

        List<PdfPaginator.PageRange> pages = PdfPaginator.paginate(heights, 50f, 20f, 250f);

        assertEquals(2, pages.size());
        assertEquals(0, pages.get(0).start);
        assertEquals(2, pages.get(0).end);
        assertEquals(50f, pages.get(0).top, 0.01f);
        assertEquals(2, pages.get(1).start);
        assertEquals(3, pages.get(1).end);
        assertEquals(20f, pages.get(1).top, 0.01f);
    }

    @Test
    public void fillsPageExactly() {
        float[] heights = {100f, 100f};

        List<PdfPaginator.PageRange> pages = PdfPaginator.paginate(heights, 50f, 20f, 250f);

        assertEquals(1, pages.size());
        assertEquals(2, pages.get(0).count());
    }

    @Test
    public void keepsOversizedFirstBlockOnItsPage() {
        float[] heights = {300f, 50f};

        List<PdfPaginator.PageRange> pages = PdfPaginator.paginate(heights, 50f, 20f, 250f);

        assertEquals(2, pages.size());
        assertEquals(1, pages.get(0).count());
        assertEquals(1, pages.get(1).count());
    }

    @Test
    public void emptyDocumentStillHasOnePage() {
        List<PdfPaginator.PageRange> pages = PdfPaginator.paginate(new float[0], 50f, 20f, 250f);

        assertEquals(1, pages.size());
        assertEquals(0, pages.get(0).count());
        assertEquals(50f, pages.get(0).top, 0.01f);
    }

    @Test
    public void nullHeightsBehavesLikeEmpty() {
        assertEquals(1, PdfPaginator.paginate(null, 50f, 20f, 250f).size());
    }
}
