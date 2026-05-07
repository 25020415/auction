package com.auction.server.repository;

import com.auction.common.models.Auction;
import com.auction.common.models.BidTransaction;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class BidDAO{
    private static final Map<Long, List<BidTransaction>> bidHistory=new ConcurrentHashMap<>();

    public void insertBid(long auctionId, BidTransaction bid){
        bidHistory.computeIfAbsent(auctionId,k->new CopyOnWriteArrayList<>());
        // phiên đấu giá chưa có lịch sử thì tạo danh sách mới
        bidHistory.get(auctionId).add(bid);
    }

    public List<BidTransaction> getBidsByAuction(long auctionId){
        if (!bidHistory.containsKey(auctionId)) {
            return new ArrayList<>();
        }
        List<BidTransaction> history=new ArrayList<>(bidHistory.getOrDefault(auctionId,new ArrayList<>()));
        // copy ra để sắp xếp mà ko ảnh hưởng data gốc
        Collections.reverse(history);
        // mới nhất lên đầu
        return history;

    }

    public BidTransaction getHighestBid(Auction auction) {
        return auction.getWinningBid();
    }
}
