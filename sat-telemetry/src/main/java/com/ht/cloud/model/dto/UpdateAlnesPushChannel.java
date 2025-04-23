package com.ht.cloud.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateAlnesPushChannel {

    /**
     * 卫星ID
     */
    @NotNull
    private Long satelliteId;

    /**
     *   微厘数推送渠道 (01:S频道, 06:X频道，如果为空，推送全部)
     */
    private String pushChannel;

}
