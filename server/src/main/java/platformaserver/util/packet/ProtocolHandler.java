package platformaserver.util.packet;

import java.io.*;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class ProtocolHandler {
    private final ArrayList<Decoder<?>> decoders = new ArrayList<>();
    private final Map<Class<?>, Integer> ids = new IdentityHashMap<>();
    private ProtocolHandler() {}

    public static ProtocolHandler init(Consumer<ProtocolHandler> consumer) {
        var p = new ProtocolHandler();
        consumer.accept(p);
        return p;
    }

    public <T extends Packet> void addPacket(Class<T> packetClass, Decoder<T> decoder) {
        this.ids.put(packetClass, this.decoders.size());
        this.decoders.add(decoder);
    }

    public Packet readPacket(DataInput input) throws IOException {
        var length = input.readUnsignedShort();

        var id = input.readUnsignedByte();
        var decoder = this.decoders.get(id);
        return decoder.read(input);
    }

    public void writePacket(DataOutput output, Packet packet) throws IOException {
        var buf = new ByteArrayOutputStream();
        var data = new DataOutputStream(buf);

        var id = this.ids.get(packet.getClass());

        data.writeByte(id);
        packet.write(data);

        output.writeShort(buf.size());
        output.write(buf.toByteArray());
    }

    public interface Decoder<T extends Packet> {
        T read(DataInput input) throws IOException;
    }
}
