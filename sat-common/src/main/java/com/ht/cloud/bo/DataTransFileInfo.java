 package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
 public class DataTransFileInfo {
    
   private Long satelliteId;
   
   private String sroucePath;
   
   private String fileName;
   
   private String outPath;
}
