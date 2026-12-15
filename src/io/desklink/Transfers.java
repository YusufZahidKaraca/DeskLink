package io.desklink;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import org.json.*;

final class Transfers {
  final Main app;
  final SharedPreferences prefs;
  LinearLayout entries, filters;
  int filter;
  final String[] choices = {"All", "Sent", "Received"};

  Transfers(Main app) {
    this.app = app;
    prefs = app.getSharedPreferences("transfer_history", 0);
  }
  JSONArray read() {
    try {
      return new JSONArray(prefs.getString("rows", "[]"));
    } catch (JSONException e) {
      return new JSONArray();
    }
  }
  void record(String id, String name, int size, String direction, String status) {
    app.runOnUiThread(() -> {
      try {
        JSONArray old = read(), next = new JSONArray();
        JSONObject row = new JSONObject()
                             .put("id", id)
                             .put("name", name)
                             .put("size", size)
                             .put("time", System.currentTimeMillis())
                             .put("direction", direction)
                             .put("status", status);
        next.put(row);
        for (int i = 0; i < old.length() && next.length() < 50; i++) {
          JSONObject prev = old.getJSONObject(i);
          if (id.equals(prev.optString("id")) && direction.equals(prev.optString("direction"))) {
            if (status.equals("Awaiting approval") && !prev.optString("status").equals("Sending"))
              return;
            row.put("time", prev.optLong("time"));
          } else
            next.put(prev);
        }
        write(next);
      } catch (JSONException ignored) {
      }
    });
  }
  void receipt(JSONObject event) {
    app.runOnUiThread(() -> {
      JSONArray rows = read();
      String id = event.optString("id"), name = event.optString("name");
      for (int i = 0; i < rows.length(); i++) {
        JSONObject r = rows.optJSONObject(i);
        if (!r.optString("direction").equals("Sent"))
          continue;
        if (!r.optString("status").matches("Sending|Awaiting approval"))
          continue;
        if (id.isEmpty() ? !name.equals(r.optString("name")) : !id.equals(r.optString("id")))
          continue;
        String status = event.optString("status", "Saved");
        if (status.matches("Saved|Declined|Failed")) {
          try {
            r.put("status", status);
            write(rows);
          } catch (JSONException ignored) {
          }
        }
        break;
      }
    });
  }
  void write(JSONArray rows) {
    prefs.edit().putString("rows", rows.toString()).apply();
    if (entries != null && entries.isAttachedToWindow())
      refresh();
  }
  int dp(int n) {
    return app.dp(n);
  }
  LinearLayout group(boolean vertical) {
    LinearLayout l = new LinearLayout(app);
    l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }
  TextView label(String text, int size, int color) {
    TextView v = app.text(text, size, color);
    v.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    return v;
  }
  View action(String glyph, String text, boolean primary, Runnable run) {
    int color = primary ? app.dark : Color.WHITE;
    LinearLayout l = group(false);
    l.setGravity(Gravity.CENTER);
    app.bg(l, primary ? app.lime : app.card);
    l.addView(Icons.make(app, glyph, color), dp(20), dp(20));
    if (!text.isEmpty()) {
      TextView t = label(text, 14, color);
      t.setPadding(dp(7), 0, 0, 0);
      l.addView(t);
    }
    l.setOnClickListener(v -> run.run());
    return l;
  }
  void downloads() {
    try {
      app.startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
    } catch (Exception e) {
      Toast.makeText(app, "Files → Downloads → DeskLink", Toast.LENGTH_LONG).show();
    }
  }
  View page() {
    ScrollView scroll = new ScrollView(app);
    LinearLayout content = group(true);
    content.setGravity(Gravity.TOP);
    content.setPadding(dp(6), 0, dp(6), dp(12));
    scroll.addView(content);
    LinearLayout head = group(false);
    head.addView(label("Transfers", 26, Color.WHITE), new LinearLayout.LayoutParams(0, -2, 1));
    View folder = action("folder", "", false, this::downloads);
    folder.setContentDescription("Open downloads");
    head.addView(folder, dp(48), dp(48));
    content.addView(head);
    content.addView(label("Bluetooth  ·  Up to 8 MiB per file", 13, app.gray), -1, dp(42));
    LinearLayout buttons = group(false);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(54), 1);
    buttons.addView(action("send", "Send file", true, () -> {
      if (app.exchange != null)
        app.exchange.pick();
      else
        app.explain();
    }), params);
    buttons.addView(new View(app), dp(8), 1);
    buttons.addView(
        action("clipboard", "Clipboard", false, () -> app.shortcut("clipboard")), params);
    content.addView(buttons);
    LinearLayout history = group(false);
    history.addView(label("History", 19, Color.WHITE), new LinearLayout.LayoutParams(0, -2, 1));
    View clear = Icons.make(app, "trash", app.gray);
    FrameLayout erase = new FrameLayout(app);
    erase.addView(clear, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
    erase.setContentDescription("Clear history");
    erase.setOnClickListener(v
        -> new AlertDialog.Builder(app)
            .setTitle("Clear transfer history?")
            .setMessage("Files on this device will stay on disk.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear", (d, i) -> write(new JSONArray()))
            .show());
    history.addView(erase, dp(48), dp(48));
    content.addView(history, -1, dp(72));
    filters = group(false);
    app.bg(filters, app.card);
    content.addView(filters, -1, dp(48));
    entries = group(true);
    content.addView(entries);
    refresh();
    return scroll;
  }
  void refresh() {
    entries.removeAllViews();
    filters.removeAllViews();
    for (int i = 0; i < choices.length; i++) {
      final int slot = i;
      TextView t = app.text(choices[i], 13, filter == i ? app.dark : app.gray);
      if (filter == i)
        app.bg(t, app.lime);
      t.setSelected(filter == i);
      t.setOnClickListener(v -> {
        filter = slot;
        refresh();
      });
      filters.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
    }
    JSONArray rows = read();
    for (int i = 0; i < rows.length(); i++) {
      JSONObject item = rows.optJSONObject(i);
      String dir = item.optString("direction"), status = item.optString("status");
      if (filter != 0 && !choices[filter].equals(dir))
        continue;
      LinearLayout row = group(false);
      boolean sent = dir.equals("Sent");
      row.addView(
          Icons.make(app, sent ? "send" : "receive", sent ? 0xff89caff : app.lime), dp(23), dp(23));
      LinearLayout info = group(true);
      info.setPadding(dp(14), dp(15), 0, dp(15));
      TextView name = label(item.optString("name"), 16, Color.WHITE);
      name.setSingleLine();
      name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
      info.addView(name, -1, -2);
      String when = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(new Date(item.optLong("time")));
      String size = android.text.format.Formatter.formatShortFileSize(app, item.optLong("size"));
      info.addView(label(dir + "  ·  " + size + "  ·  " + when, 12, app.gray));
      info.addView(label(status, 13, status.equals("Saved") ? app.lime : 0xffffbd80));
      row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
      entries.addView(row);
      View line = new View(app);
      line.setBackgroundColor(0xff303337);
      entries.addView(line, -1, 1);
    }
    if (entries.getChildCount() == 0)
      entries.addView(app.text(filter == 0 ? "No transfers yet"
                                           : "No " + choices[filter].toLowerCase() + " files yet",
                          15, app.gray),
          -1, dp(96));
  }
}
