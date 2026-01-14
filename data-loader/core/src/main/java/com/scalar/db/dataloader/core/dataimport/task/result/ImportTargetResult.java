package com.scalar.db.dataloader.core.dataimport.task.result; // 导入任务结果包，包含导入目标结果相关的类

import com.fasterxml.jackson.databind.JsonNode; // 导入Jackson库的JsonNode类，用于表示JSON节点
import com.scalar.db.dataloader.core.dataimport.task.ImportTaskAction; // 导入导入任务动作枚举，表示导入操作类型
import java.util.List; // 导入Java集合框架的List接口，用于存储错误信息列表
import lombok.Builder; // 导入Lombok的Builder注解，用于自动生成建造者模式的代码
import lombok.Value; // 导入Lombok的Value注解，用于自动生成不可变对象的代码

/** To store import target result. */ // 用于存储导入目标结果
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"}) // 抑制编译器警告：相同名称但不同含义、缺少摘要
@Builder // 使用Lombok的Builder注解，自动生成建造者模式代码，支持链式调用创建对象
@Value // 使用Lombok的Value注解，自动生成不可变对象的代码，包含getter、equals、hashCode、toString等方法
public class ImportTargetResult { // 导入目标结果类，用于存储单个导入目标的执行结果信息，包括命名空间、表名、导入动作、错误列表、数据映射状态、导入记录和状态
  String namespace; // 命名空间名称，标识数据导入的目标命名空间
  String tableName; // 表名称，标识数据导入的目标表
  ImportTaskAction importAction; // 导入任务动作，表示执行了哪种导入操作（如INSERT、UPDATE、DELETE等）
  List<String> errors; // 错误信息列表，存储导入过程中发生的所有错误描述
  boolean dataMapped; // 数据映射标志，表示源数据是否成功映射到目标表的列结构
  JsonNode importedRecord; // 导入记录，以JSON节点形式存储实际导入的数据内容
  ImportTargetResultStatus status; // 导入目标结果状态，表示导入操作的最终状态（如成功、失败、部分成功等）
}
