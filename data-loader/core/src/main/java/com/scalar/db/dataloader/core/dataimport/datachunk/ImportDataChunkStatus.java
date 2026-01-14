package com.scalar.db.dataloader.core.dataimport.datachunk; // 数据导入数据块状态包路径，包含数据块状态相关的核心类

import com.fasterxml.jackson.annotation.JsonProperty; // 导入Jackson注解，用于指定JSON序列化时的属性名映射
import com.fasterxml.jackson.databind.annotation.JsonDeserialize; // 导入Jackson反序列化注解，用于指定自定义反序列化器
import java.time.Instant; // 导入Java时间类，用于表示时间戳
import lombok.Builder; // 导入Lombok注解，用于自动生成Builder模式的构建器类
import lombok.Data; // 导入Lombok注解，用于自动生成getter、setter、equals、hashCode、toString等方法

/** A DTO to store import data chunk details. */ // 这是一个用于存储导入数据块详细信息的DTO（数据传输对象），在scalardb框架的数据加载器模块中负责记录数据块导入过程中的状态和统计信息
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"}) // 抑制编译器警告，允许同名的不同字段存在以及缺失摘要注释
@Data // Lombok注解，自动生成getter、setter、equals、hashCode、toString等方法，简化POJO类的样板代码
@Builder // Lombok注解，自动生成Builder模式的构建器类，支持链式调用构建对象实例
@JsonDeserialize(builder = ImportDataChunkStatus.ImportDataChunkStatusBuilder.class) // 指定使用自定义的Builder类进行JSON反序列化，确保反序列化过程与Builder模式兼容
public class ImportDataChunkStatus { // 数据导入数据块状态类，用于跟踪和记录数据块导入过程中的执行状态、时间统计和结果计数，是scalardb数据加载器核心模块中的关键状态管理类

  @JsonProperty("dataChunkId") // 指定JSON序列化时的属性名为"dataChunkId"，用于与外部系统进行数据交换
  private final int dataChunkId; // 数据块唯一标识符，用于区分不同的导入数据块，在并行导入场景中起到关键作用

  @JsonProperty("startTime") // 指定JSON序列化时的属性名为"startTime"，记录数据块导入开始时间
  private final Instant startTime; // 导入开始时间戳，使用Instant类型精确记录数据块开始处理的时间点，用于计算导入耗时和性能分析

  @JsonProperty("endTime") // 指定JSON序列化时的属性名为"endTime"，记录数据块导入结束时间
  private final Instant endTime; // 导入结束时间戳，使用Instant类型精确记录数据块完成处理的时间点，与startTime结合可计算总导入时长

  @JsonProperty("totalRecords") // 指定JSON序列化时的属性名为"totalRecords"，记录数据块中的总记录数
  private final int totalRecords; // 数据块中包含的总记录数量，表示该数据块需要处理的记录总数，用于计算导入进度和成功率

  @JsonProperty("successCount") // 指定JSON序列化时的属性名为"successCount"，记录成功导入的记录数
  private final int successCount; // 成功导入的记录数量，表示数据块中成功写入数据库的记录数，用于评估导入质量和问题排查

  @JsonProperty("failureCount") // 指定JSON序列化时的属性名为"failureCount"，记录导入失败的记录数
  private final int failureCount; // 导入失败的记录数量，表示数据块中导入过程中发生错误的记录数，用于错误分析和重试策略制定

  @JsonProperty("batchCount") // 指定JSON序列化时的属性名为"batchCount"，记录批处理次数
  private final int batchCount; // 批处理次数，表示数据块被分割成的批次数目，反映了数据导入的批处理策略和性能优化程度

  @JsonProperty("totalDurationInMilliSeconds") // 指定JSON序列化时的属性名为"totalDurationInMilliSeconds"，记录总耗时
  private final int totalDurationInMilliSeconds; // 总导入耗时（毫秒），表示数据块从开始到结束的完整处理时间，用于性能监控和优化

  @JsonProperty("status") // 指定JSON序列化时的属性名为"status"，记录数据块状态
  private final ImportDataChunkStatusState status; // 数据块状态枚举值，表示数据块当前的执行状态（如PENDING、RUNNING、COMPLETED、FAILED等），是scalardb数据加载器中状态机的核心组成部分

  /**
   * Explicit builder class declaration required for Javadoc generation.
   *
   * <p>This class is normally generated automatically by Lombok's {@code @Builder} annotation.
   * However, when using a custom builder method name (e.g., {@code hiddenBuilder()}), Javadoc may
   * fail to resolve references to this builder unless it is explicitly declared.
   */ // 显式声明的Builder类，用于Javadoc文档生成，解决Lombok自动生成的Builder类在某些情况下Javadoc无法正确引用的问题，确保API文档的完整性和可用性
  public static class ImportDataChunkStatusBuilder {} // 内部Builder类，虽然是空实现，但配合@Builder注解和@JsonDeserialize注解使用，确保Jackson能够正确反序列化ImportDataChunkStatus对象，是scalardb数据加载器中构建复杂对象的关键组件
}
