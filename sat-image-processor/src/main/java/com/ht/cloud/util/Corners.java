 package com.ht.cloud.util;

import org.opencv.core.Point;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class Corners {

     Point left_top;

     Point left_bottom;

     Point right_top;

     Point right_bottom;
     
     double calc_w;
}
