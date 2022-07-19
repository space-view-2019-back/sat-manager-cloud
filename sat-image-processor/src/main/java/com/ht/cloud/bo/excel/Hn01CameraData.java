package com.ht.cloud.bo.excel;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Hn01CameraData {

    private String loop_count;
    private String work_mode;
    private String output_content;
    private String raw_count;
    private String level_count;
    private String analog_gain;
    private String digital_gain;
    private String algorithm_gear;
    private String exposure_time;
    private String clock_count;
    private String AIS_enable;
    private String algorithm_parameter;
    private String focal_plane_ID;
    private String compression_ration;
    private String image_size;
    private String pluse_count;
    private String slice_total;
    private String target_total;
    private String algorithm_parameter_flag;
    private String timestamp_broadcast;
    private String type_timestamp;

}
