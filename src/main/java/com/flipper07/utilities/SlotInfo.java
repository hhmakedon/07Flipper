package com.flipper07.utilities;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SlotInfo {
    int index;
    SlotPredictedState predictedState;
    int itemId;
    long offerPrice;
    boolean isBuyOffer;
    boolean isCompleted;
}