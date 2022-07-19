package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BandCacheInfo {

    private Integer imageCount = 1;

    private Integer compressionChip = 0;

    private boolean isComplete = false;

    private String tiffPath;

    private String orbitGroup;

    private String redisKey;

    private BandDataInfo bandData;

    public String getImageKey() {
        return String.format("%s_%03d", orbitGroup, imageCount);
    }

    public String getComChipKey() {
        return String.format("%s_%02d", getImageKey(), compressionChip);
    }

}
