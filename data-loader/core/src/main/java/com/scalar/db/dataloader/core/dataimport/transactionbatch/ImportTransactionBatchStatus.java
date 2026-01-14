package com.scalar.db.dataloader.core.dataimport.transactionbatch;

import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/** Batch status details. */ // 批处理状态详细信息，用于记录导入事务批次的执行结果
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"}) // 抑制警告：允许不同包中的同名类存在，省略类摘要文档
@Builder // Lombok注解：自动生成Builder模式的构建器类，便于创建不可变对象实例
@Value // Lombok注解：自动生成getter、equals、hashCode、toString等方法，使类成为不可变值对象
public class ImportTransactionBatchStatus { // 导入事务批处理状态类，用于封装单个事务批次的执行状态信息，属于data-loader模块的事务批处理管理组件
  int dataChunkId; // 数据块ID，标识当前批处理所属的数据分块，用于在大数据量导入时进行分片管理
  int transactionBatchId; // 事务批次ID，标识当前批处理在数据块中的批次序号，用于追踪和批处理管理
  String transactionId; // 事务ID，标识ScalarDB分布式事务的唯一标识符，用于事务追踪和恢复
  List<ImportTaskResult> records; // 导入任务结果列表，包含该批次中所有记录的导入结果详情，每条记录的成功或失败状态
  List<String> errors; // 错误信息列表，记录该批次执行过程中发生的所有错误信息，用于问题诊断和日志记录
  boolean success; // 批处理成功标志，标识整个事务批次是否全部成功执行，true表示全部成功，false表示存在失败
}
