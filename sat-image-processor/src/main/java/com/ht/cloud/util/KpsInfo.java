 package com.ht.cloud.util;

import org.opencv.core.Mat;
import org.opencv.core.MatOfKeyPoint;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KpsInfo {

    private MatOfKeyPoint keyPoint;

    private Mat descriptors;

}
