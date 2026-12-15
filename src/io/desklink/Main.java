package io.desklink;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.net.*;
import android.net.wifi.*;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.JSONObject;

public class Main extends Activity {
  boolean scanning;
  void scan() {
    scanning = true;
    startPage("Scan to pair", "Center the code shown in your Linux terminal.");
    SurfaceView view = new SurfaceView(this);
    add(view, 340);
    view.getHolder().addCallback(new SurfaceHolder.Callback() {
      public void surfaceCreated(SurfaceHolder h) {
        if (!scanning || closed)
          return;
        try {
          camera = Camera.open();
          camera.setDisplayOrientation(90);
          Camera.Parameters p = camera.getParameters();
          if (p.getSupportedFocusModes().contains("continuous-picture"))
            p.setFocusMode("continuous-picture");
          for (Camera.Size sz : p.getSupportedPreviewSizes())
            if (sz.width == 1280 && sz.height == 720)
              p.setPreviewSize(1280, 720);
          camera.setParameters(p);
          camera.setPreviewDisplay(h);
          camera.startPreview();
          nextFrame();
        } catch (Exception e) {
          fail("Camera unavailable. Check permissions.");
        }
      }
      public void surfaceChanged(SurfaceHolder h, int f, int w, int height) {}
      public void surfaceDestroyed(SurfaceHolder h) {
        releaseCamera();
      }
    });
  }
  void nextFrame() {
    if (camera == null || closed)
      return;
    camera.setOneShotPreviewCallback((bytes, cam) -> {
      Camera.Size sz = cam.getParameters().getPreviewSize();
      new Thread(() -> {
        try {
          PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(
              bytes, sz.width, sz.height, 0, 0, sz.width, sz.height, false);
          String raw =
              new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(src))).getText();
          JSONObject json = new JSONObject(raw);
          if (json.getInt("desk") != 1)
            throw new IOException();
          ui(() -> {
            if (scanning) {
              scanning = false;
              releaseCamera();
              connect(json);
            }
          });
        } catch (Exception e) {
          handler.postDelayed(this::nextFrame, 150);
        }
      }).start();
    });
  }
  void releaseCamera() {
    if (camera != null) {
      camera.release();
      camera = null;
    }
  }
  final int lime = 0xffc4fa71, dark = 0xff111315, card = 0xff232629, gray = 0xffadb3b6;
  LinearLayout box;
  Camera camera;
  boolean closed;
  Link link;
  BluetoothLink bluetooth;
  Dashboard dashboard;
  Exchange exchange;
  Transfers transfers;
  JSONObject stats = new JSONObject();
  void updateStats(JSONObject data) {
    stats = data;
    if (dashboard != null)
      dashboard.update(stats);
  }
  void shortcut(String cmd) {
    if (cmd.equals("transfer")) {
      screen(4);
      return;
    }
    if (cmd.equals("clipboard")) {
      if (exchange != null)
        exchange.clipboard();
      else
        explain();
      return;
    }
    if (cmd.equals("play") || cmd.equals("previous") || cmd.equals("next")) {
      send(cmd);
      return;
    }
    if (exchange == null) {
      explain();
      return;
    }
    if (cmd.equals("lock"))
      exchange.ask("Lock this computer?", "Lock", () -> send("lock"));
    else
      send(cmd);
  }
  void explain() {
    Toast.makeText(this, "Connect via Bluetooth to use this feature.", Toast.LENGTH_SHORT).show();
  }
  protected void onActivityResult(int code, int result, Intent data) {
    super.onActivityResult(code, result, data);
    if (code == 45 && result == RESULT_OK && data != null && data.getData() != null
        && exchange != null)
      exchange.upload(data.getData());
  }
  Handler handler = new Handler(Looper.getMainLooper());
  long started;
  Chronometer timer;
  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }
  void ui(Runnable r) {
    runOnUiThread(() -> {
      if (!closed)
        r.run();
    });
  }
  void add(View v, int height) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,
        height == 0      ? 0
            : height < 0 ? -2
                         : dp(height),
        height == 0 ? 1 : 0);
    p.topMargin = dp(12);
    box.addView(v, p);
  }
  void bg(View v, int color) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(22));
    v.setBackground(g);
  }
  TextView text(String message, int sp, int color) {
    TextView t = new TextView(this);
    t.setText(message);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setGravity(Gravity.CENTER);
    if (sp > 19)
      t.setTypeface(Typeface.DEFAULT_BOLD);
    return t;
  }
  View button(String title, boolean on, Runnable run) {
    TextView v = text(title, 15, on ? dark : Color.WHITE);
    bg(v, on ? lime : card);
    v.setTypeface(Typeface.DEFAULT_BOLD);
    v.setOnClickListener(w -> {
      w.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
      run.run();
    });
    return v;
  }
  void row(int height, View... views) {
    LinearLayout l = new LinearLayout(this);
    for (View v : views) {
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
      p.setMargins(dp(3), 0, dp(3), 0);
      l.addView(v, p);
    }
    add(l, height);
  }
  void startPage(String title, String detail) {
    box.removeAllViews();
    add(text(title, 32, Color.WHITE), -1);
    add(text(detail, 16, gray), -1);
  }
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER);
    box.setBackgroundColor(dark);
    transfers = new Transfers(this);
    getWindow().setDecorFitsSystemWindows(false);
    box.setOnApplyWindowInsetsListener((view, insets) -> {
      Insets safe =
          insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
      view.setPadding(
          dp(12) + safe.left, safe.top + dp(2), dp(12) + safe.right, safe.bottom + dp(4));
      return insets;
    });
    setContentView(box);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    ImageView icon = new ImageView(this);
    icon.setImageResource(R.drawable.icon);
    add(icon, 110);
    add(text("DeskLink", 40, Color.WHITE), -1);
    add(text("Pair your phone in Linux Bluetooth settings, then open DeskLink on your computer.",
            16, gray),
        86);
    add(button("Connect via Bluetooth", true, () -> {
      if (Build.VERSION.SDK_INT >= 31
          && checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != 0)
        requestPermissions(new String[] {"android.permission.BLUETOOTH_CONNECT"}, 2);
      else
        startBluetooth();
    }), 60);
    add(button("Wi-Fi · Scan pairing code", false, () -> {
      if (checkSelfPermission("android.permission.CAMERA") == 0)
        scan();
      else
        requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
    }), 62);
    add(button("Explore controls", false, () -> screen(1)), 56);
  }
  public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(code, permissions, results);
    if (code == 2) {
      if (results.length > 0 && results[0] == 0)
        startBluetooth();
      else
        fail("Allow nearby devices in Settings.");
      return;
    }
    if (results.length > 0 && results[0] == 0)
      scan();
    else
      fail("Allow camera access to scan a code.");
  }
  void startBluetooth() {
    BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
    if (adapter == null || !adapter.isEnabled()) {
      fail("Enable Bluetooth on this phone first.");
      return;
    }
    startPage("Waiting for desktop",
        "Open DeskLink on your computer and select this phone. Keep this screen open.");
    add(button("Cancel", false, this::recreate), 56);
    bluetooth = new BluetoothLink(message -> ui(() -> fail(message)));
    exchange = new Exchange(this, bluetooth);
    bluetooth.listen(adapter, device -> ui(() -> {
      String address = device.getAddress();
      Runnable accept = () -> {
        startPage("Connecting…", "Approve remote control on your computer.");
        add(button("Cancel", false, this::recreate), 56);
        bluetooth.accept(()
                             -> ui(() -> {
          getPreferences(0).edit().putString("computer", address).apply();
          exchange.battery();
          screen(1);
        }),
            exchange);
      };
      if (address.equals(getPreferences(0).getString("computer", "")))
        accept.run();
      else
        new AlertDialog.Builder(this)
            .setTitle("Connect to this computer?")
            .setMessage(device.getName() + " · " + address)
            .setCancelable(false)
            .setPositiveButton("Connect", (d, i) -> accept.run())
            .setNegativeButton("Cancel", (d, i) -> recreate())
            .show();
    }));
  }
  void fail(String msg) {
    scanning = false;
    releaseCamera();
    startPage("Pairing stopped", msg);
    add(button("Try again", true, this::recreate), 58);
  }
  void connect(JSONObject data) {
    startPage("Connecting…", "Waiting for your desktop.");
    link = new Link(()
                        -> ui(() -> screen(0)),
        () -> ui(() -> fail("Connection lost. Start the helper and scan a fresh code.")));
    link.start(data.optString("ip"), data.optInt("port"), data.optString("key"));
  }
  void send(String cmd) {
    dispatch(cmd, 0, 0);
  }
  void dispatch(String cmd, int x, int y) {
    if (bluetooth != null)
      bluetooth.send(cmd, x, y);
    else if (link != null)
      link.send(cmd, x, y);
  }
  View key(String label, String cmd) {
    return button(label, false, () -> send(cmd));
  }
  void screen(int page) {
    if (timer != null)
      timer.stop();
    box.removeAllViews();
    LinearLayout header = new LinearLayout(this);
    header.setGravity(Gravity.CENTER_VERTICAL);
    ImageView logo = new ImageView(this);
    logo.setImageResource(R.drawable.icon);
    header.addView(logo, dp(38), dp(38));
    TextView title = text("DeskLink", 23, Color.WHITE);
    title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    header.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
    TextView state = text(link == null && bluetooth == null ? "Preview"
            : bluetooth != null                             ? "Bluetooth"
                                                            : "Wi-Fi",
        13, lime);
    header.addView(state);
    FrameLayout exit = new FrameLayout(this);
    exit.setContentDescription(link == null && bluetooth == null ? "Exit preview" : "Disconnect");
    exit.addView(Icons.make(this, "disconnect", gray),
        new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
    exit.setOnClickListener(v -> recreate());
    header.addView(exit, dp(48), dp(48));
    box.addView(header, -1, dp(54));
    dashboard = null;
    if (page == 0) {
      View pad = new Art(false);
      bg(pad, card);
      pad.setOnTouchListener(this::touch);
      add(pad, 0);
      add(text("Tap to click  ·  Two fingers to scroll", 13, gray), 25);
      row(60, key("Left click", "left"), key("Right click", "right"));
    } else if (page == 1 || page == 3) {
      dashboard = new Dashboard(this, page == 3, this::shortcut);
      add(dashboard, 0);
      dashboard.update(stats);
      if (exchange == null)
        add(text(link == null ? "Preview · Connect for live data"
                              : "Wi-Fi remote · Bluetooth required for live data",
                12, gray),
            32);
    } else if (page == 4) {
      add(transfers.page(), 0);
    } else {
      if (started == 0)
        started = SystemClock.elapsedRealtime();
      add(text("Session timer", 16, gray), 28);
      timer = new Chronometer(this);
      timer.setBase(started);
      timer.setTextColor(lime);
      timer.setTextSize(52);
      timer.setGravity(Gravity.CENTER);
      bg(timer, card);
      add(timer, 0);
      timer.start();
      add(button("Next slide  →", true, () -> send("forward")), 85);
      row(64, key("← Previous", "back"), button("Reset timer", false, () -> {
        started = SystemClock.elapsedRealtime();
        timer.setBase(started);
      }));
    }
    if (page == 0 || page == 2)
      row(48, key("Vol −", "quieter"), key("Mute", "mute"), key("Vol +", "louder"));
    LinearLayout nav = new LinearLayout(this);
    nav.setGravity(Gravity.CENTER_VERTICAL);
    String[] labels = {"Home", "Pad", "Share", "Monitor", "Slides"};
    int[] pages = {1, 0, 4, 3, 2};
    for (int i = 0; i < pages.length; i++)
      nav.addView(tab(labels[i], pages[i], page), new LinearLayout.LayoutParams(0, -1, 1));
    View divider = new View(this);
    divider.setBackgroundColor(0xff303436);
    box.addView(divider, -1, 1);
    box.addView(nav, -1, dp(74));
  }
  View tab(String name, int target, int page) {
    boolean active = target == page;
    LinearLayout item = new LinearLayout(this);
    item.setGravity(Gravity.CENTER);
    item.setOrientation(LinearLayout.VERTICAL);
    item.setContentDescription(name);
    item.setSelected(active);
    item.setOnClickListener(v -> {
      if (!active) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        screen(target);
      }
    });
    FrameLayout badge = new FrameLayout(this);
    if (active)
      bg(badge, 0xff33442b);
    badge.addView(Icons.make(this, name.toLowerCase(java.util.Locale.ROOT), active ? lime : gray),
        new FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER));
    item.addView(badge, dp(52), dp(33));
    TextView caption = text(name, 12, active ? lime : gray);
    caption.setSingleLine();
    caption.setPadding(0, dp(3), 0, 0);
    item.addView(caption, -1, -2);
    return item;
  }
  float x, y, distance, scroll;
  boolean multi;
  boolean touch(View v, MotionEvent e) {
    float nx = e.getX(), ny = e.getY(), dx = nx - x, dy = ny - y;
    x = nx;
    y = ny;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        multi = false;
        scroll = distance = 0;
        break;
      case MotionEvent.ACTION_POINTER_DOWN:
        multi = true;
        break;
      case MotionEvent.ACTION_MOVE:
        distance += Math.abs(dx) + Math.abs(dy);
        if (link == null && bluetooth == null)
          break;
        if (e.getPointerCount() > 1) {
          scroll += dy;
          if (Math.abs(scroll) > dp(18)) {
            dispatch("scroll", 0, scroll > 0 ? 1 : -1);
            scroll = 0;
          }
        } else if (!multi)
          dispatch("move", Math.round(dx), Math.round(dy));
        break;
      case MotionEvent.ACTION_UP:
        if (!multi && distance < dp(6) && e.getEventTime() - e.getDownTime() < 350)
          send("left");
        break;
    }
    return true;
  }
  class Art extends View {
    boolean wave;
    Art(boolean w) {
      super(Main.this);
      wave = w;
    }
    protected void onDraw(Canvas c) {
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      int w = getWidth(), h = getHeight();
      p.setColor(lime);
      if (wave) {
        for (int i = 0; i < 46; i++) {
          float size =
              (float) (.04 + Math.abs(Math.sin(i * .34) * Math.sin(i * .071 + 1.5)) * .64) * h;
          float left = (i + 4) * w / 54f;
          c.drawRoundRect(left, (h - size) / 2, left + w / 108f, (h + size) / 2, 5, 5, p);
        }
      } else {
        p.setColor(0xff45494c);
        for (int i = dp(14); i < w - dp(8); i += dp(17))
          for (int j = dp(14); j < h - dp(8); j += dp(17)) c.drawCircle(i, j, dp(1), p);
        p.setColor(lime);
        c.translate(w / 2f, h / 2f);
        Path cursor = new Path();
        cursor.moveTo(-dp(19), -dp(27));
        cursor.lineTo(-dp(4), dp(27));
        cursor.lineTo(dp(6), dp(7));
        cursor.lineTo(dp(27), dp(3));
        cursor.close();
        c.drawPath(cursor, p);
      }
    }
  }
  protected void onDestroy() {
    closed = true;
    scanning = false;
    handler.removeCallbacksAndMessages(null);
    releaseCamera();
    if (link != null)
      link.stop(true);
    if (exchange != null)
      exchange.silence();
    if (bluetooth != null)
      bluetooth.stop();
    super.onDestroy();
  }
}
