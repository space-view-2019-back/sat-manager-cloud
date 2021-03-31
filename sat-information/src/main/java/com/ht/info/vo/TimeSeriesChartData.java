package com.ht.info.vo;

import lombok.Data;

import java.util.Date;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-09
 **/

@Data
public class TimeSeriesChartData {
    private Date time;
    private Double value;
}
