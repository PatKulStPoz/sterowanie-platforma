package platformaserver.platform.server;

import platformaserver.util.packet.Packet;
import platformaserver.util.packet.ProtocolHandler;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public interface Packets {
    ProtocolHandler<PlatformConnection> HANDLER = ProtocolHandler.init(p -> {
        p.addPacket(Ping.class, Ping::new);
        p.addPacket(Command.class, Command::new);
        p.addPacket(UpdateData.class, UpdateData::new);
    });

    record Ping(long data) implements Packet<PlatformConnection> {
        public Ping(DataInput input, PlatformConnection connection) throws IOException {
            this(input.readLong());
        }

        @Override
        public void write(DataOutput output, PlatformConnection connection) throws IOException {
            output.writeLong(data);
        }
    }

    record Command(int id, String command) implements Packet<PlatformConnection>  {
        public Command(DataInput input, PlatformConnection connection) throws IOException {
            this(input.readUnsignedShort(), input.readUTF());
        }

        @Override
        public void write(DataOutput output, PlatformConnection connection) throws IOException {
            output.writeShort(this.id);
            output.writeUTF(this.command);
        }
    }

    record UpdateData(long time, Map<String, Object> value) implements Packet<PlatformConnection>  {
        public UpdateData(DataInput input, PlatformConnection connection) throws IOException {
            //var time = input.readLong();

            var map = new HashMap<String, Object>();

            while (true) {
                var key = input.readUnsignedShort();
                if (key == 0xFFFF) {
                    break;
                }

                var reader = connection.typedDataReaderByRawId.get(key);
                if (reader == null) {
                    throw new IOException("Invalid data provider!");
                }

                map.put(reader.id(), reader.type().read(input));
            }

            this(System.currentTimeMillis(), map);
        }

        @Override
        public void write(DataOutput output, PlatformConnection connection) throws IOException {
            //output.writeLong(this.time);
            for (var entry : this.value.entrySet()) {
                var reader = connection.typedDataReaderById.get(entry.getKey());
                if (reader == null) {
                    continue;
                }

                output.writeShort(reader.rawId());
                reader.type().write(output, entry.getValue());
            }
            output.writeShort(0xFFFF);
        }
    }
}
