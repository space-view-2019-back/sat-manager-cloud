 package com.ht.cloud.bo;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class BandTiffInfo {

    private String tiffName;
    
    private String tiffFolder;
    
    private Integer width;
    
    private Integer height;

    private Integer repeatHeight;

    public BandTiffInfo(Integer width, Integer height, Integer repeatHeight) {
        super();
        this.width = width;
        this.height = height;
        this.repeatHeight = repeatHeight;
    }
    
    public String getTiffPath() {
        return this.tiffFolder.concat("/").concat(this.getTiffName());
    }

}
