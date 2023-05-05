package com.ht.cloud.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;

/**
 * @program: sat-manager-cloud-per
 * @description: 前端路由对象
 * @author: JiachengLai
 * @create: 2022-06-28
 **/

@Data
@NoArgsConstructor
public class ParamReportVO {

    /**
     * 时间
     * */
    private String time;


    /**
     * 计数
     */
    private Long ct;

    /**
     * 最后值
     */
    private Double lastCount;


    /**
     *最小值 ;
     */
    private Double min;

    /**
     * 最大值
     */
    private Double max;

    /**
     * 平均值
     */
    private Double avg;

    /**
     * 参数值
     */
    private double paramValue;


    public List<Double> rangValues(){
        return Arrays.asList(max,min,avg);
    }

    public ParamReportVO(String time, Double min, Double max, Double avg) {
        this.time = time;
        this.min = min;
        this.max = max;
        this.avg = avg;
    }

    public ParamReportVO(String time, Long count, double paramValue) {
        this.time = time;
        this.ct = count;
        this.paramValue = paramValue;
    }

    public ParamReportVO(String time, Double lastCount) {
        this.time = time;
        this.lastCount = lastCount;
    }

}
