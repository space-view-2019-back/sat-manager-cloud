package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SatelliteKeyGroup {

    private Long satelliteId;

    private Long otherId;

    public static SatelliteKeyGroup makeGroup(String keysInfo){
      String[] checkKeys =   keysInfo.split("_");
      if(checkKeys.length == 2){
          try{
              return new SatelliteKeyGroup(Long.parseLong(checkKeys[0]),Long.parseLong(checkKeys[1]));
          }catch (Exception e){

          }
      }
        return null;
    }

    public String transKey(){
        return String.format("%s_%s",satelliteId,otherId);
    }

}
