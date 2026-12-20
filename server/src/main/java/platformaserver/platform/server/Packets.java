package platformaserver.platform.server;

import platformaserver.util.packet.Packet;
import platformaserver.util.packet.ProtocolHandler;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public interface Packets {
    ProtocolHandler HANDLER = ProtocolHandler.init(p -> {
        p.addPacket(Ping.class, Ping::new);
        p.addPacket(Command.class, Command::new);
        p.addPacket(UpdateData.class, UpdateData::new);
    });

    record Ping(long data) implements Packet {
        public Ping(DataInput input) throws IOException {
            this(input.readLong());
        }

        @Override
        public void write(DataOutput output) throws IOException {
            output.writeLong(data);
        }
    }

    record Command(int id, String command) implements Packet {
        public Command(DataInput input) throws IOException {
            this(input.readUnsignedShort(), input.readUTF());
        }

        @Override
        public void write(DataOutput output) throws IOException {
            output.writeShort(this.id);
            output.writeUTF(this.command);
        }
    }

    record UpdateData(Map<String, String> value) implements Packet {
        public UpdateData(DataInput input) throws IOException {
            var map = new HashMap<String, String>();

            while (true) {
                var key = input.readUTF();
                if (key.isEmpty()) break;
                map.put(key, input.readUTF());
            }

            this(map);
        }

        @Override
        public void write(DataOutput output) throws IOException {
            for (var entry : this.value.entrySet()) {
                output.writeUTF(entry.getKey());
                output.writeUTF(entry.getValue());
            }
            output.writeUTF("");
        }
    }
}
