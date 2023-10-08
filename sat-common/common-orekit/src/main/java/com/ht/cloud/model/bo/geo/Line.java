package com.ht.cloud.model.bo.geo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 线，由一个起点Location与一个终点Location组成
 * @author: JiachengLai
 * @create: 2022-04-25
 **/

@Data
@AllArgsConstructor
public class Line {
    /**
     * 起点
     */
    private Location startLocation;

    /**
     * 终点
     */
    private Location endLocation;
}
