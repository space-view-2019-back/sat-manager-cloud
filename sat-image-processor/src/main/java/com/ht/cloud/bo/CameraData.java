package com.ht.cloud.bo;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.*;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.annotation.Transient;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CameraData extends BaseData{

    private String packageID;
    private String cameraID;
    private String work_mode;
    private String count_20m;
    private String count_40m;
    private String B01_exposure_level;
    private String B02_exposure_level;
    private String B03_exposure_level;
    private String B04_exposure_level;
    private String B05_exposure_level;
    private String B06_exposure_level;
    private String B07_exposure_level;
    private String B08_exposure_level;
    private String exposure_time;
    private String exposure_mode;
    private String exposure_level;
    private String analog_gain;
    private String pulse_state;
    private BigDecimal GNSS_timestamp;
    private String onboard_timestamp;
    private String pulse_count;
    private String local_count;
    private String output_mode;
    private String image_mode;
    private String transmission_mode;
    private BigDecimal timestamp_broadcast;
    
    @Transient
    private BigDecimal imageTimestamp;
    
    public void calcImageTime() {
        switch (satellite) {
            case XMU1:
                if (StringUtils.isNotEmpty(pulse_count)
                        && StringUtils.isNotEmpty(local_count)) {
                    Long lc = Long.valueOf(local_count), pc = Long.valueOf(pulse_count);
                    if (ObjectUtil.isNotEmpty(GNSS_timestamp)) {
                        imageTimestamp = NumberUtil.add(GNSS_timestamp, lc > pc ? 0f : 1f, (lc - pc) * 0.000001);
                    } else {
                        imageTimestamp = NumberUtil.add(Double.valueOf(1341072000), Double.valueOf(pulse_count), NumberUtil.mul(Double.valueOf(local_count), Double.valueOf("0.000001")));
                    }
                }
                break;
            case HN01:
                imageTimestamp = NumberUtil.add(timestamp_broadcast.doubleValue(), 1.0, NumberUtil.mul(NumberUtil.sub(Double.valueOf(local_count), Double.valueOf(pulse_count)), 0.000001));
                break;
            case HN02:
                imageTimestamp = NumberUtil.add(timestamp_broadcast, Double.valueOf(pulse_count) * 0.000001);
                break;
        }

    }

    @Override
    public BigDecimal getImageTime() {
        return imageTimestamp;
    }

    @Override
    public String toString() {
        return "CameraData{" +
                "packageID='" + packageID + '\'' +
                ", imageTimestamp=" + imageTimestamp +
                '}';
    }
}
