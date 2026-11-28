package planted;

import java.util.List;
import java.util.Map;

class Planted {
    // plantedLineComment
    private final List<String> names = List.of();

    /* plantedBlockComment */
    int count() {
	return names.size();
    }

    /** plantedJavadoc */
    String first() {
        int plantedTrailing = 0;   
        return names.get(plantedTrailing);
    }

    String url() {
        //
        return "https://example.com//" /**/;
    }
}
