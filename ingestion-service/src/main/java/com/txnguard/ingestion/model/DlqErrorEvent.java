package com.txnguard.ingestion.model;

import lombok.*;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@AllArgsConstructor
@NoArgsConstructor
public class DlqErrorEvent {

    private String code;
    private String message;

    private String txnId;
    private String timestamp;

    private String originalTopic;
    private Integer originalPartition;
    private Long originalOffset;

    private String originalPayload;

}
