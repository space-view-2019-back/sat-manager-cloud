package com.ht.cloud.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TmFrameVo {

    @NotNull
    private Long satelliteId;

    @NotNull
    private Long providerId;

    @NotBlank
    private String frame;

}
