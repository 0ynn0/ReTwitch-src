package tv.retwitch.mod.emotes;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.SpannedString;
import android.text.style.ReplacementSpan;
import android.widget.TextView;

import tv.retwitch.mod.ChatSettings;
import tv.retwitch.mod.CrashReporter;

/**
 * An immutable slot at the end of Twitch's badge run. The sender survives even when both lists
 * are still loading. Bind and refresh resolve it against the current lists and image cache.
 * Keeping the same text offsets preserves Twitch's name, click and message spans.
 */
final class RteBadgeSpan extends ReplacementSpan {
    private final String sender;
    private final Drawable staff;
    private final Drawable main;
    private final int size;

    private RteBadgeSpan(String sender, Drawable staff, Drawable main, int size) {
        this.sender = sender;
        this.staff = staff;
        this.main = main;
        this.size = size;
    }

    private static RteBadgeSpan resolve(String sender, RteBadgeSpan previous) {
        boolean show = previous == null || ChatSettings.isRteBadgesEnabled();
        Drawable staff = show ? EmoteImageCache.getBadgeIfReady(RteBadgeStore.getStaffBadgeUrl(sender)) : null;
        Drawable main = show ? EmoteImageCache.getBadgeIfReady(RteBadgeStore.getBadgeUrl(sender)) : null;
        int size = staff == null && main == null ? 0 : EmoteChatHook.badgePixels();
        if (previous != null && previous.main == main && previous.staff == staff && previous.size == size) {
            return previous;
        }
        return new RteBadgeSpan(sender, staff, main, size);
    }

    static CharSequence append(CharSequence badges, String sender) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (badges != null) out.append(badges);
        out.append("\u200B", resolve(sender, null), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return new SpannedString(out);
    }

    static SpannableStringBuilder refresh(Spanned line, SpannableStringBuilder builder) {
        for (RteBadgeSpan slot : line.getSpans(0, line.length(), RteBadgeSpan.class)) {
            RteBadgeSpan updated = resolve(slot.sender, slot);
            if (updated == slot) continue;
            if (builder == null) builder = new SpannableStringBuilder(line);
            int start = builder.getSpanStart(slot);
            int end = builder.getSpanEnd(slot);
            if (start < 0 || end <= start) continue;
            builder.removeSpan(slot);
            builder.setSpan(updated, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return builder;
    }

    void attach(TextView view) {
        if (staff instanceof AnimatedEmoteDrawable) ((AnimatedEmoteDrawable) staff).attachBadge(view, this);
        if (main instanceof AnimatedEmoteDrawable) ((AnimatedEmoteDrawable) main).attachBadge(view, this);
    }

    @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
        if (size == 0) return 0;
        if (fm != null) {
            Paint.FontMetricsInt font = paint.getFontMetricsInt();
            fm.top = fm.ascent = (font.ascent + font.descent - size) / 2;
            fm.bottom = fm.descent = fm.ascent + size;
        }
        return (size + Math.round(paint.measureText(" "))) * (main != null && staff != null ? 2 : 1);
    }

    @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x,
            int top, int baseline, int bottom, Paint paint) {
        if (size == 0) return;
        try {
            // Centre on the font box like Twitch, even on a line with a tall emote.
            float y = baseline + (paint.ascent() + paint.descent() - size) / 2;
            if (staff != null) {
                drawImage(canvas, staff, x, y);
                x += size + Math.round(paint.measureText(" "));
            }
            if (main != null) drawImage(canvas, main, x, y);
        } catch (Throwable t) {
            CrashReporter.report("RTEBadges", "draw badge", t);
        }
    }

    private void drawImage(Canvas canvas, Drawable image, float x, float y) {
        Rect bounds = image.getBounds();
        if (bounds.isEmpty()) return;
        float scale = (float) size / Math.max(bounds.width(), bounds.height());
        int save = canvas.save();
        try {
            canvas.translate(x + (size - bounds.width() * scale) / 2, y + (size - bounds.height() * scale) / 2);
            canvas.scale(scale, scale);
            image.draw(canvas);
        } finally {
            canvas.restoreToCount(save);
        }
    }
}
