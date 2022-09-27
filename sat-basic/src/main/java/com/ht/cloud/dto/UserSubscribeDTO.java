package com.ht.cloud.dto;

import com.ht.cloud.entity.RUserSubscribeGroup;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;
import java.util.List;

@Data
@NoArgsConstructor
public class UserSubscribeDTO {

    @NotNull
    private Long satelliteId;

    @NotNull
    private Long paramId;

    private List<RUserSubscribeGroup> groupInfo;

}
