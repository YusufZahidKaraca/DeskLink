package io.desklink;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

public final class Icons {
  private static final float VIEWPORT = 24f;
  private static final float STROKE_WIDTH = 2f;

  private Icons() {}

  public static View make(Context context, String name, int color) {
    return new IconView(context, buildPath(name), color);
  }

  private static Path buildPath(String name) {
    Path p = new Path();
    if (name == null) {
      addFallback(p);
      return p;
    }
    switch (name) {
      case "home":
        addHome(p);
        break;
      case "pad":
        addPad(p);
        break;
      case "share":
        addShare(p);
        break;
      case "monitor":
        addMonitor(p);
        break;
      case "slides":
        addSlides(p);
        break;
      case "send":
        addSend(p);
        break;
      case "receive":
        addReceive(p);
        break;
      case "clipboard":
        addClipboard(p);
        break;
      case "folder":
        addFolder(p);
        break;
      case "disconnect":
        addDisconnect(p);
        break;
      case "trash":
        addTrash(p);
        break;
      default:
        addFallback(p);
        break;
    }
    return p;
  }

  private static void addHome(Path p) {
    // Roof
    p.moveTo(3f, 10.5f);
    p.lineTo(12f, 3f);
    p.lineTo(21f, 10.5f);

    // Walls and base
    p.moveTo(5.5f, 9.5f);
    p.lineTo(5.5f, 19.5f);
    p.quadTo(5.5f, 21f, 7f, 21f);
    p.lineTo(17f, 21f);
    p.quadTo(18.5f, 21f, 18.5f, 19.5f);
    p.lineTo(18.5f, 9.5f);

    // Door
    p.moveTo(9.5f, 21f);
    p.lineTo(9.5f, 14.5f);
    p.quadTo(9.5f, 13.5f, 10.5f, 13.5f);
    p.lineTo(13.5f, 13.5f);
    p.quadTo(14.5f, 13.5f, 14.5f, 14.5f);
    p.lineTo(14.5f, 21f);
  }

  private static void addPad(Path p) {
    // Trackpad outline
    p.addRoundRect(3f, 4f, 21f, 20f, 2.5f, 2.5f, Path.Direction.CW);

    // Button divider
    p.moveTo(3f, 15f);
    p.lineTo(21f, 15f);
    p.moveTo(12f, 15f);
    p.lineTo(12f, 20f);
  }

  private static void addShare(Path p) {
    // Up arrow (left)
    p.moveTo(8f, 19f);
    p.lineTo(8f, 5f);
    p.moveTo(4.5f, 8.5f);
    p.lineTo(8f, 5f);
    p.lineTo(11.5f, 8.5f);

    // Down arrow (right)
    p.moveTo(16f, 5f);
    p.lineTo(16f, 19f);
    p.moveTo(12.5f, 15.5f);
    p.lineTo(16f, 19f);
    p.lineTo(19.5f, 15.5f);
  }

  private static void addMonitor(Path p) {
    // Pulse chart waveform
    p.moveTo(2.5f, 12f);
    p.lineTo(6.5f, 12f);
    p.lineTo(9.5f, 4.5f);
    p.lineTo(14.5f, 19.5f);
    p.lineTo(17.5f, 12f);
    p.lineTo(21.5f, 12f);
  }

  private static void addSlides(Path p) {
    // Top rail
    p.moveTo(2.5f, 4f);
    p.lineTo(21.5f, 4f);

    // Presentation screen
    p.moveTo(4f, 4f);
    p.lineTo(4f, 14f);
    p.quadTo(4f, 16f, 6f, 16f);
    p.lineTo(18f, 16f);
    p.quadTo(20f, 16f, 20f, 14f);
    p.lineTo(20f, 4f);

    // Tripod legs
    p.moveTo(8f, 20.5f);
    p.lineTo(12f, 16f);
    p.lineTo(16f, 20.5f);
  }

  private static void addSend(Path p) {
    // Tray
    p.moveTo(4f, 15f);
    p.lineTo(4f, 18.5f);
    p.quadTo(4f, 20.5f, 6f, 20.5f);
    p.lineTo(18f, 20.5f);
    p.quadTo(20f, 20.5f, 20f, 18.5f);
    p.lineTo(20f, 15f);

    // Upward arrow
    p.moveTo(12f, 15.5f);
    p.lineTo(12f, 3.5f);
    p.moveTo(7.5f, 8f);
    p.lineTo(12f, 3.5f);
    p.lineTo(16.5f, 8f);
  }

  private static void addReceive(Path p) {
    // Tray
    p.moveTo(4f, 15f);
    p.lineTo(4f, 18.5f);
    p.quadTo(4f, 20.5f, 6f, 20.5f);
    p.lineTo(18f, 20.5f);
    p.quadTo(20f, 20.5f, 20f, 18.5f);
    p.lineTo(20f, 15f);

    // Downward arrow
    p.moveTo(12f, 3.5f);
    p.lineTo(12f, 15.5f);
    p.moveTo(7.5f, 11f);
    p.lineTo(12f, 15.5f);
    p.lineTo(16.5f, 11f);
  }

  private static void addClipboard(Path p) {
    // Top clip
    p.addRoundRect(8.5f, 2.5f, 15.5f, 6f, 1.2f, 1.2f, Path.Direction.CW);

    // Board outline
    p.moveTo(15.5f, 4.5f);
    p.lineTo(17.5f, 4.5f);
    p.quadTo(19.5f, 4.5f, 19.5f, 6.5f);
    p.lineTo(19.5f, 19.5f);
    p.quadTo(19.5f, 21.5f, 17.5f, 21.5f);
    p.lineTo(6.5f, 21.5f);
    p.quadTo(4.5f, 21.5f, 4.5f, 19.5f);
    p.lineTo(4.5f, 6.5f);
    p.quadTo(4.5f, 4.5f, 6.5f, 4.5f);
    p.lineTo(8.5f, 4.5f);

    // Content lines
    p.moveTo(8.5f, 11.5f);
    p.lineTo(15.5f, 11.5f);
    p.moveTo(8.5f, 15.5f);
    p.lineTo(13.5f, 15.5f);
  }

  private static void addFolder(Path p) {
    p.moveTo(3f, 6.5f);
    p.quadTo(3f, 4.5f, 5f, 4.5f);
    p.lineTo(9.2f, 4.5f);
    p.quadTo(10.2f, 4.5f, 10.8f, 5.3f);
    p.lineTo(12f, 7f);
    p.lineTo(19f, 7f);
    p.quadTo(21f, 7f, 21f, 9f);
    p.lineTo(21f, 17.5f);
    p.quadTo(21f, 19.5f, 19f, 19.5f);
    p.lineTo(5f, 19.5f);
    p.quadTo(3f, 19.5f, 3f, 17.5f);
    p.close();
  }

  private static void addDisconnect(Path p) {
    // Power / disconnect symbol
    p.moveTo(12f, 3f);
    p.lineTo(12f, 11.5f);
    p.addArc(4.5f, 5.5f, 19.5f, 20.5f, -50f, 280f);
  }

  private static void addTrash(Path p) {
    // Lid bar
    p.moveTo(3.5f, 6.5f);
    p.lineTo(20.5f, 6.5f);

    // Lid handle
    p.moveTo(9f, 6.5f);
    p.lineTo(9f, 4.5f);
    p.quadTo(9f, 3.5f, 10f, 3.5f);
    p.lineTo(14f, 3.5f);
    p.quadTo(15f, 3.5f, 15f, 4.5f);
    p.lineTo(15f, 6.5f);

    // Bin body
    p.moveTo(5.5f, 6.5f);
    p.lineTo(6.5f, 19f);
    p.quadTo(6.6f, 20.5f, 8.2f, 20.5f);
    p.lineTo(15.8f, 20.5f);
    p.quadTo(17.4f, 20.5f, 17.5f, 19f);
    p.lineTo(18.5f, 6.5f);

    // Inner vertical ribs
    p.moveTo(10f, 10.5f);
    p.lineTo(10f, 16.5f);
    p.moveTo(14f, 10.5f);
    p.lineTo(14f, 16.5f);
  }

  private static void addFallback(Path p) {
    p.addCircle(12f, 12f, 8f, Path.Direction.CW);
  }

  private static final class IconView extends View {
    private final Path path;
    private final Paint paint;
    private final int defaultSizePx;

    IconView(Context context, Path path, int color) {
      super(context);
      this.path = path;
      this.paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      this.paint.setStyle(Paint.Style.STROKE);
      this.paint.setStrokeWidth(STROKE_WIDTH);
      this.paint.setStrokeCap(Paint.Cap.ROUND);
      this.paint.setStrokeJoin(Paint.Join.ROUND);
      this.paint.setColor(color);
      float density = context.getResources().getDisplayMetrics().density;
      this.defaultSizePx = Math.max(1, Math.round(VIEWPORT * density));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
      int w = resolveSize(defaultSizePx + getPaddingLeft() + getPaddingRight(), widthMeasureSpec);
      int h = resolveSize(defaultSizePx + getPaddingTop() + getPaddingBottom(), heightMeasureSpec);
      setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
      int padLeft = getPaddingLeft();
      int padTop = getPaddingTop();
      int availW = getWidth() - padLeft - getPaddingRight();
      int availH = getHeight() - padTop - getPaddingBottom();
      if (availW <= 0 || availH <= 0) {
        return;
      }
      float size = Math.min(availW, availH);
      float scale = size / VIEWPORT;
      float dx = padLeft + (availW - size) * 0.5f;
      float dy = padTop + (availH - size) * 0.5f;

      canvas.save();
      canvas.translate(dx, dy);
      canvas.scale(scale, scale);
      canvas.drawPath(path, paint);
      canvas.restore();
    }
  }
}
