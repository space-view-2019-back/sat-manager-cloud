package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TypeEnums {
    POINT((short) 1, "Point"),
    LINE_STRING((short) 2, "LineString"),
    POLYGON((short) 3, "Polygon"),
    MULTILIPOINT((short) 4, "MultiPoint"),
    MULTILINESTRING((short) 5, "MultiLineString"),
    MULTIPOLYGON((short) 6, "MultiPolygon");

    private final Short value;
    private final String desc;


}
