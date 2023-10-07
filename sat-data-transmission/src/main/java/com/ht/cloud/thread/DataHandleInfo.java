 package com.ht.cloud.thread;

 import com.ht.cloud.dto.TaskDataHandleDTO;
 import com.ht.cloud.entity.BTaskData;
 import com.ht.cloud.enums.TaskDataTypeEnum;
 import lombok.AllArgsConstructor;
 import lombok.Data;
 import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DataHandleInfo {
     
     private BTaskData taskData;

     private String redisKey;
     
     TaskDataTypeEnum taskTypeEnum;

     private TaskDataHandleDTO handleConfig;
     
     private String channelDatPath = null;
     
     private Long stationId = null;

    public DataHandleInfo(BTaskData taskData, String redisKey, TaskDataTypeEnum taskTypeEnum,
        TaskDataHandleDTO handleConfig) {
        super();
        this.taskData = taskData;
        this.redisKey = redisKey;
        this.taskTypeEnum = taskTypeEnum;
        this.handleConfig = handleConfig;
    }
    

}
