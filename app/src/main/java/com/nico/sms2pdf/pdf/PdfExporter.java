package com.nico.sms2pdf.pdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import com.nico.sms2pdf.R;
import com.nico.sms2pdf.data.SmsConversation;
import com.nico.sms2pdf.data.SmsRecord;
import com.nico.sms2pdf.util.Attachments;
import com.nico.sms2pdf.util.Dates;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Génère un PDF A4 « historique de conversation » : en-tête avec contact et
 * statistiques, bulles reçues/ envoyées, séparateurs de jour, pieds de page.
 */
public final class PdfExporter {

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;

    private static final float MARGIN = 44f;
    private static final float CONTENT_LEFT = MARGIN;
    private static final float CONTENT_RIGHT = PAGE_WIDTH - MARGIN;
    private static final float CONTENT_WIDTH = CONTENT_RIGHT - CONTENT_LEFT;
    private static final float MAX_BUBBLE_WIDTH = CONTENT_WIDTH * 0.74f;
    private static final float BUBBLE_PAD_H = 12f;
    private static final float BUBBLE_PAD_V = 9f;
    private static final float CAPTION_HEIGHT = 14f;
    private static final float MESSAGE_GAP = 13f;
    private static final float DAY_BLOCK_HEIGHT = 36f;
    private static final float END_BLOCK_HEIGHT = 34f;

    private static final float FIRST_CONTENT_TOP = 186f;
    private static final float NEXT_CONTENT_TOP = 78f;
    private static final float CONTENT_BOTTOM = 786f;
    private static final float HEADER_HEIGHT = 160f;

    /** Taille maximale d'une photo affichée, en points PDF (A4 = 595 pt). */
    private static final float PHOTO_MAX_WIDTH = 200f;
    private static final float PHOTO_MAX_HEIGHT = 260f;
    private static final float PHOTO_GAP = 12f;

    private static final int HEADER_BG = 0xFF083D33;
    private static final int HEADER_GLOW = 0xFF0D4A3E;
    private static final int HEADER_MUTED = 0xFF9CC9BF;
    private static final int HEADER_SOFT = 0xFFC9E3DC;
    private static final int INK = 0xFF12211E;
    private static final int MUTED = 0xFF5C6B67;
    private static final int RULE = 0xFFDFE6E3;
    private static final int IN_BG = 0xFFFFFFFF;
    private static final int OUT_BG = 0xFFDCF0E8;
    private static final int DAY_BG = 0xFFEDF2F0;

    private static final Typeface SANS = Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private final Context context;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint bodyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint namePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint chipPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint photoPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PdfExporter(Context context) {
        this.context = context.getApplicationContext();
        bodyPaint.setColor(INK);
        bodyPaint.setTextSize(10.3f);
        bodyPaint.setTypeface(SANS);
        bodyPaint.setSubpixelText(true);
        chipPaint.setColor(MUTED);
        chipPaint.setTextSize(8.3f);
        chipPaint.setTypeface(MEDIUM);
        chipPaint.setTextAlign(Paint.Align.CENTER);
    }

    public static final class Result {
        public final File file;
        public final String fileName;
        public final int pageCount;
        public final PdfStats stats;
        public final int photos;

        Result(File file, String fileName, int pageCount, PdfStats stats, int photos) {
            this.file = file;
            this.fileName = fileName;
            this.pageCount = pageCount;
            this.stats = stats;
            this.photos = photos;
        }
    }

    /** Accès aux photos d'un MMS, chargées une par une pendant le rendu. */
    public interface PhotoLoader {
        /** Dimensions source (largeur, hauteur), ou null si la photo est illisible. */
        int[] size(long partId);

        Bitmap load(long partId);
    }

    public Result export(SmsConversation conversation, List<SmsRecord> messages) throws IOException {
        return export(conversation, messages, null);
    }

    /**
     * @param photos chargeur de photos, ou null pour ne pas les insérer (le PDF
     *               indique alors seulement leur nombre).
     */
    public Result export(SmsConversation conversation, List<SmsRecord> messages, PhotoLoader photos)
            throws IOException {
        List<SmsRecord> ordered = new ArrayList<>(messages);
        ordered.sort(Comparator.comparingLong(record -> record.date));
        PdfStats stats = PdfStats.of(ordered);
        long generatedAt = System.currentTimeMillis();

        List<Block> blocks = buildBlocks(ordered, stats, photos);
        int photoCount = 0;
        for (Block block : blocks) {
            if (block.kind == Block.PHOTO) {
                photoCount++;
            }
        }
        float[] heights = new float[blocks.size()];
        for (int i = 0; i < blocks.size(); i++) {
            heights[i] = blocks.get(i).height;
        }
        List<PdfPaginator.PageRange> pages =
                PdfPaginator.paginate(heights, FIRST_CONTENT_TOP, NEXT_CONTENT_TOP, CONTENT_BOTTOM);

        File directory = new File(context.getCacheDir(), "exports");
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Dossier de cache indisponible");
        }
        String fileName = ExportNaming.pdfFileName(conversation.displayName(), generatedAt);
        File output = new File(directory, fileName);

        PdfDocument document = new PdfDocument();
        try {
            for (int i = 0; i < pages.size(); i++) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, i + 1).create();
                PdfDocument.Page page = document.startPage(info);
                drawPage(page.getCanvas(), i, pages.size(), pages.get(i), blocks, conversation, stats,
                        generatedAt, photos);
                document.finishPage(page);
            }
            try (BufferedOutputStream stream = new BufferedOutputStream(new FileOutputStream(output))) {
                document.writeTo(stream);
            }
        } catch (IOException | RuntimeException error) {
            //noinspection ResultOfMethodCallIgnored
            output.delete();
            throw error;
        } finally {
            document.close();
        }
        return new Result(output, fileName, pages.size(), stats, photoCount);
    }

    // ---------------------------------------------------------------- layout

    private static final class Block {
        static final int DAY = 0;
        static final int MESSAGE = 1;
        static final int END = 2;
        static final int PHOTO = 3;

        final int kind;
        float height;
        float bubbleWidth;
        float bubbleHeight;
        String text;
        StaticLayout layout;
        boolean outgoing;
        long photoPartId;
        float photoWidth;
        float photoHeight;

        Block(int kind) {
            this.kind = kind;
        }
    }

    private List<Block> buildBlocks(List<SmsRecord> ordered, PdfStats stats, PhotoLoader photos) {
        List<Block> blocks = new ArrayList<>();
        long lastDay = Long.MIN_VALUE;
        for (SmsRecord record : ordered) {
            long day = Dates.startOfDay(record.date);
            if (day != lastDay) {
                Block separator = new Block(Block.DAY);
                separator.text = Dates.longDate(record.date);
                separator.height = DAY_BLOCK_HEIGHT;
                blocks.add(separator);
                lastDay = day;
            }
            blocks.add(messageBlock(record));
            if (photos != null && !record.photoIds.isEmpty()) {
                addPhotoBlocks(blocks, record, photos);
            }
        }
        Block end = new Block(Block.END);
        if (ordered.isEmpty()) {
            end.text = "Aucun message dans cette conversation.";
        } else {
            end.text = "Fin de l'historique · " + countLabel(stats.total);
        }
        end.height = END_BLOCK_HEIGHT;
        blocks.add(end);
        return blocks;
    }

    /**
     * Une photo par bloc, dimensionnée à partir de ses seules métadonnées : le
     * bitmap n'est décodé qu'au moment du dessin pour ne jamais garder tout un
     * fil en mémoire.
     */
    private void addPhotoBlocks(List<Block> blocks, SmsRecord record, PhotoLoader photos) {
        for (Long partId : record.photoIds) {
            if (partId == null || partId <= 0) {
                continue;
            }
            int[] size = photos.size(partId);
            float[] fitted = PhotoFit.fit(
                    size == null ? 0 : size[0],
                    size == null ? 0 : size[1],
                    PHOTO_MAX_WIDTH, PHOTO_MAX_HEIGHT);
            if (fitted == null) {
                continue;
            }
            Block block = new Block(Block.PHOTO);
            block.photoPartId = partId;
            block.outgoing = record.isOutgoing();
            block.photoWidth = fitted[0];
            block.photoHeight = fitted[1];
            block.height = fitted[1] + PHOTO_GAP;
            blocks.add(block);
        }
    }

    private Block messageBlock(SmsRecord record) {
        int textWidth = (int) (MAX_BUBBLE_WIDTH - 2 * BUBBLE_PAD_H);
        String body = Attachments.display(record.body, record.attachments, record.photos);
        StaticLayout layout = StaticLayout.Builder
                .obtain(body, 0, body.length(), bodyPaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(3.2f, 1f)
                .setIncludePad(false)
                .setMaxLines(32)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();

        float lineWidth = 0f;
        for (int line = 0; line < layout.getLineCount(); line++) {
            lineWidth = Math.max(lineWidth, layout.getLineWidth(line));
        }

        Block block = new Block(Block.MESSAGE);
        block.layout = layout;
        block.outgoing = record.isOutgoing();
        block.bubbleWidth = Math.max(76f, Math.min(MAX_BUBBLE_WIDTH, lineWidth + 2 * BUBBLE_PAD_H));
        block.bubbleHeight = layout.getHeight() + 2 * BUBBLE_PAD_V;
        block.height = CAPTION_HEIGHT + block.bubbleHeight + MESSAGE_GAP;
        block.text = (block.outgoing ? "Envoyé" : "Reçu") + " · " + Dates.time(record.date);
        return block;
    }

    // ---------------------------------------------------------------- paint

    private void drawPage(Canvas canvas, int pageIndex, int totalPages, PdfPaginator.PageRange range,
                          List<Block> blocks, SmsConversation conversation, PdfStats stats,
                          long generatedAt, PhotoLoader photos) {
        if (pageIndex == 0) {
            drawFirstHeader(canvas, conversation, stats);
        } else {
            drawRunningHeader(canvas, conversation);
        }

        float y = range.top;
        for (int i = range.start; i < range.end; i++) {
            Block block = blocks.get(i);
            if (block.kind == Block.DAY) {
                drawDay(canvas, block, y);
            } else if (block.kind == Block.MESSAGE) {
                drawMessage(canvas, block, y);
            } else if (block.kind == Block.PHOTO) {
                if (photos != null) {
                    drawPhoto(canvas, block, y, photos);
                }
            } else {
                text(canvas, block.text, PAGE_WIDTH / 2f, y + 21f, 8.4f, MUTED, SANS, Paint.Align.CENTER);
            }
            y += block.height;
        }
        drawFooter(canvas, pageIndex + 1, totalPages, generatedAt);
    }

    private void drawFirstHeader(Canvas canvas, SmsConversation conversation, PdfStats stats) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(HEADER_BG);
        canvas.drawRect(0, 0, PAGE_WIDTH, HEADER_HEIGHT, fill);

        fill.setColor(HEADER_GLOW);
        canvas.drawCircle(PAGE_WIDTH - 24f, 2f, 92f, fill);

        textSpaced(canvas, context.getString(R.string.pdf_brand), MARGIN, 42f, 8.6f, HEADER_MUTED);
        text(canvas, "HISTORIQUE DES MESSAGES", CONTENT_RIGHT, 42f, 8.6f, HEADER_MUTED, MEDIUM, Paint.Align.RIGHT);

        namePaint.setTextSize(23f);
        namePaint.setTypeface(MEDIUM);
        namePaint.setColor(0xFFFFFFFF);
        CharSequence name = TextUtils.ellipsize(
                conversation.displayName(), namePaint, CONTENT_WIDTH, TextUtils.TruncateAt.END);
        canvas.drawText(name.toString(), CONTENT_LEFT, 82f, namePaint);

        String number = conversation.primaryAddress();
        text(canvas, number.isEmpty() ? "—" : number, CONTENT_LEFT, 104f, 10.5f, HEADER_SOFT, SANS, Paint.Align.LEFT);

        String statsLine = countLabel(stats.total) + " · " + receivedLabel(stats.received) + " · " + sentLabel(stats.sent);
        text(canvas, statsLine, CONTENT_LEFT, 125f, 9.6f, HEADER_SOFT, SANS, Paint.Align.LEFT);

        if (stats.total > 0) {
            text(canvas, "Période : " + Dates.range(stats.firstDate, stats.lastDate),
                    CONTENT_LEFT, 143f, 9.6f, HEADER_MUTED, SANS, Paint.Align.LEFT);
        }
    }

    private void drawRunningHeader(Canvas canvas, SmsConversation conversation) {
        namePaint.setTextSize(10.5f);
        namePaint.setTypeface(MEDIUM);
        namePaint.setColor(INK);
        CharSequence name = TextUtils.ellipsize(
                conversation.displayName(), namePaint, CONTENT_WIDTH * 0.6f, TextUtils.TruncateAt.END);
        canvas.drawText(name.toString(), CONTENT_LEFT, 46f, namePaint);
        text(canvas, conversation.primaryAddress(), CONTENT_RIGHT, 46f, 9.2f, MUTED, SANS, Paint.Align.RIGHT);

        fill.setColor(RULE);
        canvas.drawRect(MARGIN, 55f, CONTENT_RIGHT, 56f, fill);
    }

    private void drawDay(Canvas canvas, Block block, float y) {
        float width = Math.min(CONTENT_WIDTH - 40f, chipPaint.measureText(block.text) + 22f);
        float left = (PAGE_WIDTH - width) / 2f;
        float top = y + 7f;
        fill.setColor(DAY_BG);
        canvas.drawRoundRect(left, top, left + width, top + 19f, 9.5f, 9.5f, fill);
        chipPaint.setColor(MUTED);
        canvas.drawText(block.text, PAGE_WIDTH / 2f, top + 13f, chipPaint);
    }

    private void drawMessage(Canvas canvas, Block block, float y) {
        float captionX = block.outgoing ? CONTENT_RIGHT : CONTENT_LEFT;
        text(canvas, block.text, captionX, y + 9.5f, 8.2f, MUTED, SANS,
                block.outgoing ? Paint.Align.RIGHT : Paint.Align.LEFT);

        float left = block.outgoing ? CONTENT_RIGHT - block.bubbleWidth : CONTENT_LEFT;
        float top = y + CAPTION_HEIGHT;
        float right = left + block.bubbleWidth;
        float bottom = top + block.bubbleHeight;

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(block.outgoing ? OUT_BG : IN_BG);
        canvas.drawRoundRect(left, top, right, bottom, 11f, 11f, fill);

        if (!block.outgoing) {
            fill.setStyle(Paint.Style.STROKE);
            fill.setStrokeWidth(0.7f);
            fill.setColor(RULE);
            canvas.drawRoundRect(left, top, right, bottom, 11f, 11f, fill);
            fill.setStyle(Paint.Style.FILL);
        }

        canvas.save();
        canvas.translate(left + BUBBLE_PAD_H, top + BUBBLE_PAD_V);
        block.layout.draw(canvas);
        canvas.restore();
    }

    private void drawPhoto(Canvas canvas, Block block, float y, PhotoLoader photos) {
        Bitmap bitmap = photos.load(block.photoPartId);
        if (bitmap == null) {
            return;
        }
        float left = block.outgoing ? CONTENT_RIGHT - block.photoWidth : CONTENT_LEFT;
        float top = y + 2f;
        Rect source = new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight());
        RectF target = new RectF(left, top, left + block.photoWidth, top + block.photoHeight);
        photoPaint.setFilterBitmap(true);
        canvas.drawBitmap(bitmap, source, target, photoPaint);

        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(0.6f);
        fill.setColor(RULE);
        canvas.drawRect(target, fill);
        fill.setStyle(Paint.Style.FILL);
    }

    private void drawFooter(Canvas canvas, int page, int totalPages, long generatedAt) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(RULE);
        canvas.drawRect(MARGIN, PAGE_HEIGHT - 42f, CONTENT_RIGHT, PAGE_HEIGHT - 41.2f, fill);

        String left = context.getString(R.string.pdf_brand) + " · "
                + context.getString(R.string.pdf_generated, Dates.fullStamp(generatedAt));
        text(canvas, left, MARGIN, PAGE_HEIGHT - 26f, 7.6f, MUTED, SANS, Paint.Align.LEFT);
        text(canvas, context.getString(R.string.pdf_page, page, totalPages),
                CONTENT_RIGHT, PAGE_HEIGHT - 26f, 7.6f, MUTED, SANS, Paint.Align.RIGHT);
    }

    private void text(Canvas canvas, String value, float x, float baseline, float size,
                      int color, Typeface face, Paint.Align align) {
        textPaint.setTypeface(face);
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        textPaint.setTextAlign(align);
        textPaint.setLetterSpacing(0f);
        canvas.drawText(value, x, baseline, textPaint);
    }

    private void textSpaced(Canvas canvas, String value, float x, float baseline, float size, int color) {
        textPaint.setTypeface(MEDIUM);
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setLetterSpacing(0.09f);
        canvas.drawText(value, x, baseline, textPaint);
        textPaint.setLetterSpacing(0f);
    }

    private static String countLabel(int count) {
        return count + (count > 1 ? " messages" : " message");
    }

    private static String receivedLabel(int count) {
        return count + (count > 1 ? " reçus" : " reçu");
    }

    private static String sentLabel(int count) {
        return count + (count > 1 ? " envoyés" : " envoyé");
    }

    /** Conservé pour les traces et futurs réglages de mise en page. */
    public static String describePageFormat() {
        return String.format(Locale.US, "A4 %dx%d", PAGE_WIDTH, PAGE_HEIGHT);
    }
}
