package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.io.Column;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class ResultInterpreter { // 结果解释器类，负责将对象存储记录转换为ScalarDB的Result对象，支持投影列过滤，线程安全设计以支持并发访问
  private final List<String> projections; // 投影列列表，指定需要从记录中提取哪些列，空列表表示提取所有列
  private final TableMetadata metadata; // 表元数据，包含表的列定义、数据类型等信息，用于验证和转换列值

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public ResultInterpreter(List<String> projections, TableMetadata metadata) { // 构造函数，初始化结果解释器，接收投影列列表和表元数据
    this.projections = Collections.unmodifiableList(Objects.requireNonNull(projections)); // 将投影列列表转换为不可修改列表，确保线程安全，防止外部修改
    this.metadata = Objects.requireNonNull(metadata); // 保存表元数据，非空检查确保元数据有效
  }

  public Result interpret(ObjectStorageRecord record) { // 解释方法，将对象存储记录转换为ScalarDB的Result对象，根据投影列过滤数据
    Map<String, Column<?>> ret = new HashMap<>(); // 创建结果列映射，用于存储转换后的列数据

    if (projections.isEmpty()) { // 如果投影列表为空，表示需要提取所有列
      metadata.getColumnNames().forEach(name -> add(ret, name, record, metadata)); // 遍历表元数据中的所有列名，逐个添加到结果映射中
    } else { // 如果投影列表不为空，表示只提取指定的列
      projections.forEach(name -> add(ret, name, record, metadata)); // 遍历投影列表中的列名，逐个添加到结果映射中
    }

    return new ResultImpl(ret, metadata); // 使用转换后的列映射和表元数据创建并返回ResultImpl对象
  }

  private void add( // 私有辅助方法，将指定列从记录中提取并转换为Column对象，添加到结果映射中
      Map<String, Column<?>> columns, // 目标列映射，用于存储转换后的列数据
      String name, // 要提取的列名
      ObjectStorageRecord record, // 源对象存储记录
      TableMetadata metadata) { // 表元数据，用于获取列的数据类型信息
    Object value; // 声明列值变量，用于存储从记录中提取的原始值
    if (record.getPartitionKey().containsKey(name)) { // 检查列名是否存在于分区键中
      value = record.getPartitionKey().get(name); // 从分区键中获取列值
    } else if (record.getClusteringKey().containsKey(name)) { // 检查列名是否存在于聚类键中
      value = record.getClusteringKey().get(name); // 从聚类键中获取列值
    } else { // 如果列名既不在分区键也不在聚类键中
      value = record.getValues().get(name); // 从普通值字段中获取列值
    }

    columns.put(name, ColumnValueMapper.convert(value, name, metadata.getColumnDataType(name))); // 使用ColumnValueMapper将原始值转换为Column对象，并添加到结果映射中，转换时考虑列名和数据类型
  }
}
