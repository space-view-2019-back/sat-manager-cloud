package com.ht.cloud.model.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;

@Data
@EqualsAndHashCode(callSuper = false)
public class PolygonBO {
    private String type;
    private ArrayList<ArrayList<ArrayList<Double>>> coordinates;
}
