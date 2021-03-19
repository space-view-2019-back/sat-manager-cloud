package com.ht.info.netty.factory;

import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.client.instruction.BNU1InstructionClient;
import com.ht.info.netty.client.receive.BNU1ReceiveClient;
import com.ht.info.utils.netty.NettyClientUtil;

public class NettyClientFactory {

    public static BaseClient makeNettyClient(String clientName, String clientDesc, String ip, String port) {
        int portNum = Integer.parseInt(port);
        switch (clientName) {
//            case "SuSat1Receive":
//                SuSat1ReceiveClient suSat1ReceiveClient = new SuSat1ReceiveClient(ip, portNum, clientDesc);
//                NettyClientUtil.suSat1ReceiveClient = suSat1ReceiveClient;
//                return suSat1ReceiveClient;
            case "BNU1Receive":
                BNU1ReceiveClient bnu1ReceiveClient = new BNU1ReceiveClient(ip, portNum, clientDesc);
                NettyClientUtil.bnu1ReceiveClient = bnu1ReceiveClient;
                return bnu1ReceiveClient;
//            case "DES1Receive":
//                DES1ReceiveClient des1ReceiveClient = new DES1ReceiveClient(ip, portNum, clientDesc);
//                NettyClientUtil.des1ReceiveClient = des1ReceiveClient;
//                return des1ReceiveClient;
//            case "KT1AReceive":
//                KT1AReceiveClient KT1AReceiveClient = new KT1AReceiveClient(ip, portNum, clientDesc);
//                NettyClientUtil.KT1AReceiveClient = KT1AReceiveClient;
//                return KT1AReceiveClient;
//            case "SuSat1Instruction":
//                SuSat1InstructionClient suSat1InstructionClient = new SuSat1InstructionClient(ip, portNum, clientDesc);
//                NettyClientUtil.suSat1InstructionClient = suSat1InstructionClient;
//                return suSat1InstructionClient;
            case "BNU1Instruction":
                BNU1InstructionClient bnu1InstructionClient = new BNU1InstructionClient(ip, portNum, clientDesc);
                NettyClientUtil.bnu1InstructionClient = bnu1InstructionClient;
                return bnu1InstructionClient;
            default:
                return null;
        }
    }


}
