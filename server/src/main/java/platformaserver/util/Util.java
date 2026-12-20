package platformaserver.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public class Util {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
}
