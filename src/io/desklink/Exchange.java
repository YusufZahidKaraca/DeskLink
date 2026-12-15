package io.desklink;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.util.Base64;
import android.widget.Toast;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

final class Exchange {
  static final int LIMIT = 8388608, BLOCK = 12288;
  final Main owner;
  final BluetoothLink link;
  final AtomicBoolean sending = new AtomicBoolean();
  ByteArrayOutputStream partial;
  String filename, incomingId;
  int expected;
  Ringtone ring;
  Exchange(Main owner, BluetoothLink link) {
    this.owner = owner;
    this.link = link;
  }
  void notifyUser(String message) {
    owner.ui(() -> Toast.makeText(owner, message, Toast.LENGTH_LONG).show());
  }
  void event(String type, String key, Object value) {
    try {
      link.line(new JSONObject().put("type", type).put(key, value).toString());
    } catch (Exception e) {
      notifyUser("Could not send message.");
    }
  }
  void battery() {
    int level = owner.getSystemService(BatteryManager.class)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    if (level >= 0 && level <= 100)
      event("battery", "level", level);
    if (!link.closed)
      owner.handler.postDelayed(this::battery, 60000);
  }
  void ask(String title, String action, Runnable yes) {
    owner.ui(()
                 -> new AlertDialog.Builder(owner)
                     .setTitle(title)
                     .setPositiveButton(action, (d, i) -> yes.run())
                     .setNegativeButton("Cancel", null)
                     .show());
  }
  void clipboard() {
    ClipData clip = owner.getSystemService(ClipboardManager.class).getPrimaryClip();
    CharSequence text =
        clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).getText();
    if (text == null || text.length() < 1 || text.length() > 4096) {
      notifyUser("Copy 1–4096 characters first.");
      return;
    }
    ask("Send clipboard text to this computer?", "Send",
        () -> event("clip", "text", text.toString()));
  }
  void pick() {
    if (sending.get()) {
      notifyUser("A transfer is already running.");
      return;
    }
    owner.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                     .setType("*/*")
                                     .addCategory(Intent.CATEGORY_OPENABLE),
        45);
  }
  static String hash(byte[] bytes) throws Exception {
    StringBuilder result = new StringBuilder();
    for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
      result.append(String.format("%02x", b & 255));
    return result.toString();
  }
  void upload(Uri uri) {
    if (!sending.compareAndSet(false, true))
      return;
    new Thread(() -> {
      String uid = java.util.UUID.randomUUID().toString();
      String name = "Shared file";
      int size = 0;
      try {
        ContentResolver resolver = owner.getContentResolver();

        try (Cursor c = resolver.query(
                 uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
          if (c != null && c.moveToFirst() && !c.isNull(0))
            name = c.getString(0);
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = resolver.openInputStream(uri)) {
          byte[] buffer = new byte[BLOCK];
          for (int n; (n = in.read(buffer)) != -1;) {
            if (bytes.size() + n > LIMIT)
              throw new IOException();
            bytes.write(buffer, 0, n);
          }
        }
        byte[] data = bytes.toByteArray();
        size = data.length;
        owner.transfers.record(uid, name, size, "Sent", "Sending");
        link.writeLine(new JSONObject()
                .put("type", "begin")
                .put("id", uid)
                .put("name", name)
                .put("size", data.length)
                .toString());
        for (int i = 0; i < data.length; i += BLOCK) {
          String encoded =
              Base64.encodeToString(data, i, Math.min(BLOCK, data.length - i), Base64.NO_WRAP);
          link.writeLine("{\"type\":\"chunk\",\"data\":\"" + encoded + "\"}");
        }
        link.writeLine(new JSONObject().put("type", "end").put("sha", hash(data)).toString());
        owner.transfers.record(uid, name, size, "Sent", "Awaiting approval");
        notifyUser("Sent for approval.");
      } catch (Exception e) {
        owner.transfers.record(uid, name, size, "Sent", "Failed");
        notifyUser("Send failed. Choose a file up to 8 MiB.");
      } finally {
        sending.set(false);
      }
    }).start();
  }
  void receive(String line) throws Exception {
    JSONObject data = new JSONObject(line);
    switch (data.getString("type")) {
      case "stats":
        owner.ui(() -> owner.updateStats(data));
        break;
      case "receipt":
        owner.transfers.receipt(data);
        notifyUser(data.optString("status", "Saved") + " · " + data.optString("name"));
        break;
      case "ring":
        owner.ui(() -> {
          silence();
          ring = RingtoneManager.getRingtone(
              owner, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
          if (ring != null) {
            ring.play();
            owner.handler.postDelayed(this::silence, 10000);
          }
          new AlertDialog.Builder(owner)
              .setTitle("Your computer is calling")
              .setPositiveButton("Stop", (d, i) -> silence())
              .setOnCancelListener(d -> silence())
              .show();
        });
        break;
      case "clip":
        String text = data.getString("text");
        if (text.length() <= 8192)
          ask("Copy text from computer?", "Copy",
              ()
                  -> owner.getSystemService(ClipboardManager.class)
                      .setPrimaryClip(ClipData.newPlainText("DeskLink", text)));
        break;
      case "begin":
        incomingId = data.optString("id", java.util.UUID.randomUUID().toString());
        expected = data.getInt("size");
        filename =
            new File(data.getString("name")).getName().replaceAll("[\\p{Cntrl}\\p{Cf}]", "_");
        if (expected < 0 || expected > LIMIT || filename.startsWith(".")
            || filename.trim().isEmpty())
          throw new IOException();
        partial = new ByteArrayOutputStream();
        break;
      case "chunk":
        byte[] block = Base64.decode(data.getString("data"), Base64.NO_WRAP);
        if (partial == null || block.length > BLOCK || partial.size() + block.length > expected)
          throw new IOException();
        partial.write(block);
        break;
      case "end":
        if (partial == null || partial.size() != expected)
          throw new IOException();
        byte[] bytes = partial.toByteArray();
        partial = null;
        if (!hash(bytes).equals(data.getString("sha")))
          throw new IOException();
        String name = filename;
        String uid = incomingId;
        owner.ui(()
                     -> new AlertDialog.Builder(owner)
                         .setTitle("Save to Downloads/DeskLink?")
                         .setMessage(name + " · "
                             + android.text.format.Formatter.formatFileSize(owner, bytes.length))
                         .setPositiveButton(
                             "Save", (d, i) -> new Thread(() -> save(name, bytes, uid)).start())
                         .setNegativeButton(
                             "Decline", (d, i) -> complete(uid, name, bytes.length, "Declined"))
                         .setOnCancelListener(d -> complete(uid, name, bytes.length, "Declined"))
                         .show());
        break;
    }
  }
  void silence() {
    if (ring != null)
      ring.stop();
  }
  void complete(String id, String name, int size, String status) {
    owner.transfers.record(id, name, size, "Received", status);
    try {
      link.line(new JSONObject()
              .put("type", "receipt")
              .put("id", id)
              .put("name", name)
              .put("status", status)
              .toString());
    } catch (JSONException ignored) {
    }
  }
  void save(String name, byte[] bytes, String uid) {
    ContentResolver resolver = owner.getContentResolver();
    Uri pending = null;
    try {
      ContentValues values = new ContentValues();
      values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
      values.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/DeskLink/");
      values.put(MediaStore.MediaColumns.IS_PENDING, 1);
      pending = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
      try (OutputStream out = resolver.openOutputStream(pending)) {
        out.write(bytes);
      }
      values.clear();
      values.put(MediaStore.MediaColumns.IS_PENDING, 0);
      if (resolver.update(pending, values, null, null) != 1)
        throw new IOException();
      pending = null;
      notifyUser("Saved to Downloads/DeskLink");
      complete(uid, name, bytes.length, "Saved");
    } catch (Exception e) {
      complete(uid, name, bytes.length, "Failed");
      notifyUser("Unable to save file.");
    } finally {
      if (pending != null)
        try {
          resolver.delete(pending, null, null);
        } catch (Exception ignored) {
        }
    }
  }
}
