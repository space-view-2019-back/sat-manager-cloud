package com.ht.cloud.model.vo;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class WeatherInfo {

    private String cityid;

    private String city;

    private String wea;

    private String tem;

    private String win;

    private String air;

    @JsonAlias("update_time")
    private String updateTime;

    @JsonAlias("wea_img")
    private String weaImg;

    @JsonAlias("tem_day")
    private String temDay;

    @JsonAlias("tem_night")
    private String temNight;
    @JsonAlias("win_speed")
    private String winSpeed;
    @JsonAlias("win_meter")
    private String winMeter;

}
