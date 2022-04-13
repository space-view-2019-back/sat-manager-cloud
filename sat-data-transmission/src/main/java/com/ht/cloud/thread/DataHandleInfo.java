 package com.ht.cloud.thread;

import java.util.List;

import com.ht.cloud.entity.BTaskData;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DataHandleInfo {
     
     private BTaskData taskData;

     private String redisKey;

     private List<String> handleChannels;

}
