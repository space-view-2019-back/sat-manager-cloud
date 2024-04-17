package com.ht.cloud.model.dto;

import com.ht.cloud.utils.JacksonUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-04-11
 **/
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class GnssForecastDTO {

    private Long satelliteId;

    private Integer inputGnssDataMinutes;

    private LocalDateTime t0;

    private Integer forecastMinutes;

    public static void main(String[] args) {
        GnssForecastDTO gnssForecastDTO = new GnssForecastDTO().setSatelliteId(19L).setInputGnssDataMinutes(180).setT0(LocalDateTime.now()).setForecastMinutes(10080);
        JacksonUtil.toJsonString(gnssForecastDTO);
    }
}
