package platformaserver.util.packet;

import java.io.DataOutput;
import java.io.IOException;

public interface Packet {
    void write(DataOutput output) throws IOException;
}
