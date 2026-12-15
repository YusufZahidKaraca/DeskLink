package io.desklink;
import android.bluetooth.*;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class BluetoothLink {
  static final UUID SERVICE = UUID.fromString("9db57924-a156-4487-b000-b09ec5e3519f");
  final ExecutorService writes = Executors.newSingleThreadExecutor();
  volatile BluetoothServerSocket server;
  volatile BluetoothSocket socket;
  volatile boolean closed;
  volatile OutputStream output;
  final Consumer<String> error;
  BluetoothLink(Consumer<String> error) {
    this.error = error;
  }
  void listen(BluetoothAdapter adapter, Consumer<BluetoothDevice> approve) {
    new Thread(() -> {
      try (BluetoothServerSocket listener =
               adapter.listenUsingRfcommWithServiceRecord("DeskLink", SERVICE)) {
        server = listener;
        if (closed)
          return;
        socket = listener.accept();
        if (closed) {
          socket.close();
          return;
        }
        BluetoothDevice remote = socket.getRemoteDevice();
        if (remote.getBondState() != BluetoothDevice.BOND_BONDED)
          throw new IOException();
        approve.accept(remote);
      } catch (Exception e) {
        fail();
      }
    }).start();
  }
  void accept(Runnable ready, Exchange exchange) {
    new Thread(() -> {
      try {
        output = socket.getOutputStream();
        output.write("DESKLINK/1\n".getBytes("US-ASCII"));
        InputStream in = socket.getInputStream();
        if (in.read() != 1)
          throw new IOException();
        ready.run();
        BufferedInputStream stream = new BufferedInputStream(in);
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int c; (c = stream.read()) != -1;) {
          if (c == 10) {
            exchange.receive(line.toString("UTF-8"));
            line.reset();
          } else if (line.size() < 32768)
            line.write(c);
          else
            throw new IOException();
        }
      } catch (Exception ignored) {
      }
      fail();
    }).start();
  }
  void send(String cmd, int x, int y) {
    line(cmd + " " + x + " " + y);
  }
  private final Object writer = new Object();
  void writeLine(String message) throws IOException {
    if (closed || output == null)
      throw new IOException();
    synchronized (writer) {
      output.write((message + "\n").getBytes("UTF-8"));
    }
  }
  void line(String message) {
    if (closed || output == null)
      return;
    try {
      writes.execute(() -> {
        try {
          writeLine(message);
        } catch (IOException e) {
          fail();
        }
      });
    } catch (RejectedExecutionException ignored) {
    }
  }
  synchronized void fail() {
    if (!closed) {
      stop();
      error.accept(
          "Bluetooth disconnected. Reopen Bluetooth mode and reconnect from your computer.");
    }
  }
  synchronized void stop() {
    closed = true;
    writes.shutdownNow();
    try {
      if (server != null)
        server.close();
    } catch (Exception ignored) {
    }
    try {
      if (socket != null)
        socket.close();
    } catch (Exception ignored) {
    }
  }
}
