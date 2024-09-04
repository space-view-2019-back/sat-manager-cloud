package com.ht.cloud.model.vo;

import com.ht.cloud.model.entity.SDatablock;
import com.ht.cloud.model.entity.STmpkgblock;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class FrameDetailVO {

    /**
     * 指令日志
     */
    private SDatablock  datablock;

    /**
     */
    @Builder.Default
    private List<STmpkgblock> pkgList = new ArrayList<>();

}
