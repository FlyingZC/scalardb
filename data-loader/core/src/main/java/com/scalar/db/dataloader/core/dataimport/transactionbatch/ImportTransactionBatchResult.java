package com.scalar.db.dataloader.core.dataimport.transactionbatch;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/** Transaction batch result. */
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"})
@Builder
@Value
@JsonDeserialize(builder = ImportTransactionBatchResult.ImportTransactionBatchResultBuilder.class)
public class ImportTransactionBatchResult { // 表示事务批次导入的结果对象，用于记录每个事务批次的执行情况，包含批次ID、事务ID、导入记录、错误信息等关键信息，采用不可变对象设计模式
  @JsonProperty("dataChunkId")
  int dataChunkId; // 数据块的唯一标识符，用于标识当前事务批次所属的数据块

  @JsonProperty("transactionBatchId")
  int transactionBatchId; // 事务批次的唯一标识符，用于标识当前的事务批次

  @JsonProperty("transactionId")
  String transactionId; // 事务的唯一标识符，用于追踪和关联具体的事务执行

  @JsonProperty("records")
  List<ImportTaskResult> records; // 导入任务的结果列表，包含该事务批次中所有记录的导入结果详情

  @JsonProperty("errors")
  List<String> errors; // 错误信息列表，记录该事务批次执行过程中发生的所有错误

  @JsonProperty("success")
  boolean success; // 批次执行是否成功的标志，true表示成功，false表示失败

  /**
   * Explicit builder class declaration required for Javadoc generation.
   *
   * <p>This class is normally generated automatically by Lombok's {@code @Builder} annotation.
   * However, when使用自定义构建器方法名称（例如 {@code hiddenBuilder()}），Javadoc可能
   * 无法解析对此构建器的引用，除非显式声明它。
   */
  public static class ImportTransactionBatchResultBuilder {} // 显式声明的构建器类，用于通过构建器模式创建ImportTransactionBatchResult实例，支持Javadoc生成，确保Lombok生成的构建器能够被正确引用
}
