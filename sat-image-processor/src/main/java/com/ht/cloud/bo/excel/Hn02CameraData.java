package com.ht.cloud.bo.excel;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Hn02CameraData {

    private String work_mode;
    private String frame_count;
    private String row_count;
    private String exposure_level;
    private String exposure_mode;
    private String exposure_time;
    private String analog_gain;
    private String digital_gain;
    private String row_start_position;
    private String column_start_position;
    private String pulse_image_diff;
    private String pulse_count;
    private String timestamp_broadcast;
    private String output_content;
    private String prestore_parameter;
    private String temperature_sensor;
    private String dark_level;
    private String bad_point_correction;
    private String uniformity_correction;
    private String white_balance_correction;
    private String data_output_mode;
    private String compression_mode;
    private String compression_ratio;
    private String focus_count;
    private String focus_direction;
    private String focus_step;

}
