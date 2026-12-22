package platformaserver.util.packet;

import java.io.DataOutput;
import java.io.IOException;

public interface Packet<T> {
    void write(DataOutput output, T context) throws IOException;
}
