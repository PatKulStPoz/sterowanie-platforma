package platformaserver.util.packet;

import java.io.*;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class ProtocolHandler<T> {
    private final ArrayList<Decoder<T, ?>> decoders = new ArrayList<>();
    private final Map<Class<?>, Integer> ids = new IdentityHashMap<>();
    private ProtocolHandler() {}

    public static <T> ProtocolHandler<T> init(Consumer<ProtocolHandler<T>> consumer) {
        var p = new ProtocolHandler();
        consumer.accept(p);
        return p;
    }

    public <X extends Packet<T>> void addPacket(Class<X> packetClass, Decoder<T, X> decoder) {
        this.ids.put(packetClass, this.decoders.size());
        this.decoders.add(decoder);
    }

    public Packet<T> readPacket(DataInput input, T context) throws IOException {
        var id = input.readUnsignedByte();
        var decoder = this.decoders.get(id);
        return decoder.read(input, context);
    }

    public void writePacket(DataOutput output, T context, Packet<T> packet) throws IOException {
        var buf = new ByteArrayOutputStream();
        var data = new DataOutputStream(buf);

        var id = this.ids.get(packet.getClass());

        data.writeByte(id);
        packet.write(data, context);

        output.writeShort(buf.size());
        output.write(buf.toByteArray());
    }

    public interface Decoder<X, T extends Packet<X>> {
        T read(DataInput input, X context) throws IOException;
    }
}
