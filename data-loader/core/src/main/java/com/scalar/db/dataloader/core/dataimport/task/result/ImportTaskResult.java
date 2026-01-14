package com.scalar.db.dataloader.core.dataimport.task.result;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/** A DTO to store the import task result */ // 用于存储导入任务结果的数据传输对象（DTO），封装单行数据导入的执行结果信息
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"}) // 抑制编译器警告：允许不同上下文中同名但类型不同的成员，以及缺失摘要文档的警告
@Builder // 使用Lombok自动生成Builder模式构建器，支持链式调用创建对象实例
@Value // 使用Lombok自动生成不可变对象，包含getter、equals、hashCode、toString等方法，所有字段默认为final
@JsonDeserialize(builder = ImportTaskResult.ImportTaskResultBuilder.class) // 指定Jackson反序列化时使用自定义的Builder类来构建对象实例
public class ImportTaskResult { // 导入任务结果类，表示单行数据在导入过程中的执行结果，包含行号、目标结果、原始记录和数据块标识
  @JsonProperty("rowNumber") // 指定JSON序列化/反序列化时使用的属性名称为"rowNumber"
  int rowNumber; // 行号，标识当前导入数据在源文件中的行位置，用于定位和追踪导入问题

  @JsonProperty("targets") // 指定JSON序列化/反序列化时使用的属性名称为"targets"
  List<ImportTargetResult> targets; // 目标结果列表，包含该行数据在各个目标表中的导入执行结果，每个ImportTargetResult对应一个目标表的导入状态

  @JsonProperty("rawRecord") // 指定JSON序列化/反序列化时使用的属性名称为"rawRecord"
  JsonNode rawRecord; // 原始记录，以JSON节点形式存储该行的原始数据内容，用于调试和问题排查

  @JsonProperty("dataChunkId") // 指定JSON序列化/反序列化时使用的属性名称为"dataChunkId"
  int dataChunkId; // 数据块标识，标识该行数据所属的数据分块ID，用于并行导入时的任务分组和批处理管理

  /**
   * Explicit builder class declaration required for Javadoc generation. // 显式声明的Builder类，专门用于Javadoc文档生成
   *
   * <p>This class is normally generated automatically by Lombok's {@code @Builder} annotation. // 该类通常由Lombok的@Builder注解自动生成
   * However, when using a custom builder method name (e.g., {@code hiddenBuilder()}), Javadoc may // 但当使用自定义构建器方法名（如hiddenBuilder()）时，Javadoc可能
   * fail to resolve references to this builder unless it is explicitly declared. // 无法解析对该构建器的引用，除非显式声明该类
   */
  public static class ImportTaskResultBuilder {} // ImportTaskResult的静态内部Builder类，由Lombok自动生成构建逻辑，支持链式调用构建ImportTaskResult实例
}
