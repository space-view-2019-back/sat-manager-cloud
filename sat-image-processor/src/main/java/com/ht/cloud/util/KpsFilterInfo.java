 package com.ht.cloud.util;

import java.util.ArrayList;
import java.util.List;

import org.opencv.core.KeyPoint;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class KpsFilterInfo {
    
    private List<KeyPoint> goodKpsList = new ArrayList<>();
    
    private List<KeyPoint> removeKpsList = new ArrayList<>();
    
    private List<double[]> goodDesList = new ArrayList<>();
    
    private List<double[]> removeDesList = new ArrayList<>();

}
