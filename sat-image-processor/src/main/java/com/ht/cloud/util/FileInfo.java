package com.ht.cloud.util;

import java.math.BigDecimal;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class FileInfo {

    private BigDecimal lastTime = new BigDecimal(0);

    private Integer fileIndex = 0;
    
    private String folder;
}
