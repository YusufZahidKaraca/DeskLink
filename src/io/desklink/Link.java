package io.desklink;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Link {
  final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  final Runnable online, offline;
  DatagramSocket socket;
  Mac mac;
  long seq;
  boolean paired;
  volatile boolean stopped;
  Link(Runnable up, Runnable down) {
    online = up;
    offline = down;
  }
  static byte[] bytes(String s) {
    return s.getBytes(StandardCharsets.US_ASCII);
  }
  byte[] sign(String msg) {
    StringBuilder b = new StringBuilder();
    for (byte v : mac.doFinal(bytes(msg)))
      b.append(Character.forDigit((v & 255) >> 4, 16)).append(Character.forDigit(v & 15, 16));
    return bytes(b.toString());
  }
  void start(String ip, int port, String key) {
    worker.execute(() -> {
      try {
        byte[] secret = new byte[32];
        if (!key.matches("[a-f0-9]{64}") || !ip.matches("[0-9.]{7,15}"))
          throw new IllegalArgumentException();
        for (int i = 0; i < 32; i++)
          secret[i] = (byte) Integer.parseInt(key.substring(i * 2, i * 2 + 2), 16);
        InetAddress address = InetAddress.getByName(ip);
        if (!address.isSiteLocalAddress() && !address.isLoopbackAddress())
          throw new IllegalArgumentException();
        mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        socket = new DatagramSocket();
        socket.connect(address, port);
        socket.setSoTimeout(1200);
        worker.scheduleWithFixedDelay(this::ping, 0, 3, TimeUnit.SECONDS);
      } catch (Exception e) {
        stop(false);
      }
    });
  }
  void write(String cmd, int x, int y) throws Exception {
    String msg = (++seq) + " " + cmd + " " + x + " " + y;
    byte[] packet = bytes(new String(sign(msg), StandardCharsets.US_ASCII) + " " + msg);
    socket.send(new DatagramPacket(packet, packet.length));
  }
  int missed;
  void ping() {
    try {
      write("ping", 0, 0);
      byte[] reply = new byte[65];
      DatagramPacket packet = new DatagramPacket(reply, reply.length);
      socket.receive(packet);
      if (!MessageDigest.isEqual(
              sign("ack " + seq), java.util.Arrays.copyOf(reply, packet.getLength())))
        throw new SecurityException();
      missed = 0;
      if (!paired) {
        paired = true;
        online.run();
      }
    } catch (Exception e) {
      if (++missed >= 2)
        stop(false);
    }
  }
  void send(String cmd, int x, int y) {
    if (stopped)
      return;
    try {
      worker.execute(() -> {
        try {
          if (paired)
            write(cmd, x, y);
        } catch (Exception e) {
          stop(false);
        }
      });
    } catch (RejectedExecutionException ignored) {
    }
  }
  synchronized void stop(boolean requested) {
    if (stopped)
      return;
    stopped = true;
    worker.execute(() -> {
      try {
        if (paired)
          write("bye", 0, 0);
      } catch (Exception ignored) {
      } finally {
        if (socket != null)
          socket.close();
      }
    });
    worker.shutdown();
    if (!requested)
      offline.run();
  }
}
