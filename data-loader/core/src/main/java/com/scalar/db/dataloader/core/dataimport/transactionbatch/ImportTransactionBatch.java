package com.scalar.db.dataloader.core.dataimport.transactionbatch;

import com.scalar.db.dataloader.core.dataimport.datachunk.ImportRow;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/** Transaction batch details. */
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"})
@Builder
@Value
public class ImportTransactionBatch { // 事务批次详情类，用于封装单个事务批次的相关信息，使用 Lombok 的 @Builder 和 @Value 注解简化代码
  int transactionBatchId; // 事务批次唯一标识符，用于区分不同的事务批次
  List<ImportRow> sourceData; // 该批次包含的源数据行列表，每行代表一个需要导入的数据记录
}
