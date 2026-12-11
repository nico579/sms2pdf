package com.nico.sms2pdf.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * Découpage des blocs du PDF en pages. Logique pure (sans Canvas) pour être
 * couverte par les tests unitaires : hauteurs en points, marges incluses.
 */
public final class PdfPaginator {

    private PdfPaginator() {
    }

    public static final class PageRange {
        public final int start;
        public final int end;
        public final float top;

        PageRange(int start, int end, float top) {
            this.start = start;
            this.end = end;
            this.top = top;
        }

        public int count() {
            return end - start;
        }
    }

    public static List<PageRange> paginate(float[] blockHeights, float firstTop, float nextTop, float bottomLimit) {
        List<PageRange> pages = new ArrayList<>();
        int count = blockHeights == null ? 0 : blockHeights.length;
        if (count == 0) {
            pages.add(new PageRange(0, 0, firstTop));
            return pages;
        }
        int start = 0;
        float top = firstTop;
        float y = firstTop;
        for (int i = 0; i < count; i++) {
            float height = Math.max(0f, blockHeights[i]);
            boolean pageHasContent = i > start;
            if (pageHasContent && y + height > bottomLimit) {
                pages.add(new PageRange(start, i, top));
                start = i;
                top = nextTop;
                y = nextTop;
            }
            y += height;
        }
        pages.add(new PageRange(start, count, top));
        return pages;
    }
}
