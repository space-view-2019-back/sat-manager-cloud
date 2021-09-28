package com.ht.cloud.util;

import org.opencv.core.Mat;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MatVo {

    private double min;
    private double max;
    private double[][] matData;
    private double[][] lineData;
    private Mat mat;
    private String path;

    public MatVo(double min) {
        super();
        this.min = min;
    }

    public MatVo(String path, double min) {
        super();
        this.path = path;
        this.min = min;
    }
    
}
