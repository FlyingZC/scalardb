package com.scalar.db.util; // 工具类包，提供ScalarDB框架中常用的静态方法集合

import com.google.common.annotations.VisibleForTesting; // 导入Google的可见性测试注解，用于标记测试可见的方法
import com.scalar.db.api.ConditionalExpression; // 导入条件表达式接口，用于构建查询条件
import com.scalar.db.api.ConditionalExpression.Operator; // 导入条件操作符枚举，定义比较运算符类型
import com.scalar.db.api.Delete; // 导入删除操作接口
import com.scalar.db.api.DeleteBuilder; // 导入删除操作构建器接口
import com.scalar.db.api.Get; // 导入获取操作接口
import com.scalar.db.api.GetBuilder; // 导入获取操作构建器接口
import com.scalar.db.api.GetWithIndex; // 导入使用索引的获取操作接口
import com.scalar.db.api.Insert; // 导入插入操作接口
import com.scalar.db.api.InsertBuilder; // 导入插入操作构建器接口
import com.scalar.db.api.LikeExpression; // 导入LIKE表达式接口，用于模糊匹配
import com.scalar.db.api.Operation; // 导入操作基类接口，所有数据操作的基础类型
import com.scalar.db.api.Put; // 导入放置操作接口
import com.scalar.db.api.PutBuilder; // 导入放置操作构建器接口
import com.scalar.db.api.Result; // 导入查询结果接口
import com.scalar.db.api.Scan; // 导入扫描操作接口
import com.scalar.db.api.ScanBuilder; // 导入扫描操作构建器接口
import com.scalar.db.api.ScanWithIndex; // 导入使用索引的扫描操作接口
import com.scalar.db.api.Selection; // 导入选择条件接口
import com.scalar.db.api.Selection.Conjunction; // 导入连接条件接口，表示AND逻辑
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的schema信息
import com.scalar.db.api.Update; // 导入更新操作接口
import com.scalar.db.api.UpdateBuilder; // 导入更新操作构建器接口
import com.scalar.db.api.UpdateIf; // 导入条件更新接口
import com.scalar.db.api.UpdateIfExists; // 导入存在时更新接口
import com.scalar.db.api.Upsert; // 导入插入或更新操作接口
import com.scalar.db.api.UpsertBuilder; // 导入插入或更新操作构建器接口
import com.scalar.db.common.CoreError; // 导入核心错误枚举，定义标准错误消息
import com.scalar.db.io.BigIntColumn; // 导入长整型列类
import com.scalar.db.io.BigIntValue; // 导入长整型值类
import com.scalar.db.io.BlobColumn; // 导入二进制大对象列类
import com.scalar.db.io.BlobValue; // 导入二进制大对象值类
import com.scalar.db.io.BooleanColumn; // 导入布尔型列类
import com.scalar.db.io.BooleanValue; // 导入布尔型值类
import com.scalar.db.io.Column; // 导入列基类接口，表示数据列
import com.scalar.db.io.DoubleColumn; // 导入双精度浮点列类
import com.scalar.db.io.DoubleValue; // 导入双精度浮点值类
import com.scalar.db.io.FloatColumn; // 导入单精度浮点列类
import com.scalar.db.io.FloatValue; // 导入单精度浮点值类
import com.scalar.db.io.IntColumn; // 导入整型列类
import com.scalar.db.io.IntValue; // 导入整型值类
import com.scalar.db.io.Key; // 导入键类，表示主键或聚类键
import com.scalar.db.io.TextColumn; // 导入文本列类
import com.scalar.db.io.TextValue; // 导入文本值类
import com.scalar.db.io.Value; // 导入值基类接口，表示列的值
import java.util.HashSet; // 导入哈希集合类，用于存储不重复的元素
import java.util.LinkedHashSet; // 导入链式哈希集合类，保持插入顺序
import java.util.List; // 导入列表接口
import java.util.Map; // 导入映射接口
import java.util.Optional; // 导入可选容器类，用于可能为null的值
import java.util.Set; // 导入集合接口
import java.util.concurrent.CompletionService; // 导入完成服务类，用于异步任务管理
import java.util.concurrent.Future; // 导入Future接口，表示异步计算结果
import java.util.regex.Pattern; // 导入正则表达式类，用于模式匹配
import java.util.stream.Collectors; // 导入收集器类，用于stream操作
import javax.annotation.Nullable; // 导入可空注解，标记可能为null的参数

public final class ScalarDbUtils { // 工具类，提供ScalarDB框架中常用的静态方法，设计为final类防止继承

  private ScalarDbUtils() {} // 私有构造函数，防止实例化，确保工具类只能通过静态方法调用

  @SuppressWarnings("unchecked") // 抑制未检查类型转换警告，因为类型转换在运行时是安全的
  public static <T extends Operation> List<T> copyAndSetTargetToIfNot( // 批量复制操作列表并设置目标命名空间和表名（如果未设置）
      List<T> operations, Optional<String> namespace, Optional<String> tableName) { // 操作列表、可选的命名空间、可选的表名
    return operations.stream() // 将操作列表转换为流式处理
        .map(o -> (T) copyAndSetTargetToIfNot(o, namespace, tableName)) // 对每个操作调用单元素复制方法，强制转换为泛型类型T
        .collect(Collectors.toList()); // 将流转换回列表并返回
  }

  public static Operation copyAndSetTargetToIfNot( // 复制单个操作并设置目标命名空间和表名（如果未设置）
      Operation operation, Optional<String> namespace, Optional<String> tableName) { // 操作对象、可选的命名空间、可选的表名
    if (operation instanceof Get) { // 如果操作是Get类型
      return copyAndSetTargetToIfNot((Get) operation, namespace, tableName); // 调用Get类型的复制方法
    } else if (operation instanceof Scan) { // 如果操作是Scan类型
      return copyAndSetTargetToIfNot((Scan) operation, namespace, tableName); // 调用Scan类型的复制方法
    } else if (operation instanceof Put) { // 如果操作是Put类型
      return copyAndSetTargetToIfNot((Put) operation, namespace, tableName); // 调用Put类型的复制方法
    } else if (operation instanceof Delete) { // 如果操作是Delete类型
      return copyAndSetTargetToIfNot((Delete) operation, namespace, tableName); // 调用Delete类型的复制方法
    } else if (operation instanceof Insert) { // 如果操作是Insert类型
      return copyAndSetTargetToIfNot((Insert) operation, namespace, tableName); // 调用Insert类型的复制方法
    } else if (operation instanceof Upsert) { // 如果操作是Upsert类型
      return copyAndSetTargetToIfNot((Upsert) operation, namespace, tableName); // 调用Upsert类型的复制方法
    } else { // 其他情况
      assert operation instanceof Update; // 断言操作必须是Update类型
      return copyAndSetTargetToIfNot((Update) operation, namespace, tableName); // 调用Update类型的复制方法
    }
  }

  public static Get copyAndSetTargetToIfNot( // 复制Get操作并设置目标命名空间和表名（如果未设置）
      Get get, Optional<String> namespace, Optional<String> tableName) { // Get操作对象、可选的命名空间、可选的表名
    GetBuilder.BuildableGetOrGetWithIndexFromExisting builder = Get.newBuilder(get); // 从现有Get操作创建构建器，复制所有属性
    if (!get.forNamespace().isPresent() && namespace.isPresent()) { // 如果Get操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!get.forTable().isPresent() && tableName.isPresent()) { // 如果Get操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Get ret = builder.build(); // 构建新的Get操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Get操作
  }

  public static Scan copyAndSetTargetToIfNot( // 复制Scan操作并设置目标命名空间和表名（如果未设置）
      Scan scan, Optional<String> namespace, Optional<String> tableName) { // Scan操作对象、可选的命名空间、可选的表名
    ScanBuilder.BuildableScanOrScanAllFromExisting builder = Scan.newBuilder(scan); // 从现有Scan操作创建构建器，复制所有属性
    if (!scan.forNamespace().isPresent() && namespace.isPresent()) { // 如果Scan操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!scan.forTable().isPresent() && tableName.isPresent()) { // 如果Scan操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Scan ret = builder.build(); // 构建新的Scan操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Scan操作
  }

  public static Put copyAndSetTargetToIfNot( // 复制Put操作并设置目标命名空间和表名（如果未设置）
      Put put, Optional<String> namespace, Optional<String> tableName) { // Put操作对象、可选的命名空间、可选的表名
    PutBuilder.BuildableFromExisting builder = Put.newBuilder(put); // 从现有Put操作创建构建器，复制所有属性
    if (!put.forNamespace().isPresent() && namespace.isPresent()) { // 如果Put操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!put.forTable().isPresent() && tableName.isPresent()) { // 如果Put操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Put ret = builder.build(); // 构建新的Put操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Put操作
  }

  public static Delete copyAndSetTargetToIfNot( // 复制Delete操作并设置目标命名空间和表名（如果未设置）
      Delete delete, Optional<String> namespace, Optional<String> tableName) { // Delete操作对象、可选的命名空间、可选的表名
    DeleteBuilder.BuildableFromExisting builder = Delete.newBuilder(delete); // 从现有Delete操作创建构建器，复制所有属性
    if (!delete.forNamespace().isPresent() && namespace.isPresent()) { // 如果Delete操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!delete.forTable().isPresent() && tableName.isPresent()) { // 如果Delete操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Delete ret = builder.build(); // 构建新的Delete操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Delete操作
  }

  public static Insert copyAndSetTargetToIfNot( // 复制Insert操作并设置目标命名空间和表名（如果未设置）
      Insert insert, Optional<String> namespace, Optional<String> tableName) { // Insert操作对象、可选的命名空间、可选的表名
    InsertBuilder.BuildableFromExisting builder = Insert.newBuilder(insert); // 从现有Insert操作创建构建器，复制所有属性
    if (!insert.forNamespace().isPresent() && namespace.isPresent()) { // 如果Insert操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!insert.forTable().isPresent() && tableName.isPresent()) { // 如果Insert操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Insert ret = builder.build(); // 构建新的Insert操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Insert操作
  }

  public static Upsert copyAndSetTargetToIfNot( // 复制Upsert操作并设置目标命名空间和表名（如果未设置）
      Upsert upsert, Optional<String> namespace, Optional<String> tableName) { // Upsert操作对象、可选的命名空间、可选的表名
    UpsertBuilder.BuildableFromExisting builder = Upsert.newBuilder(upsert); // 从现有Upsert操作创建构建器，复制所有属性
    if (!upsert.forNamespace().isPresent() && namespace.isPresent()) { // 如果Upsert操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!upsert.forTable().isPresent() && tableName.isPresent()) { // 如果Upsert操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Upsert ret = builder.build(); // 构建新的Upsert操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Upsert操作
  }

  public static Update copyAndSetTargetToIfNot( // 复制Update操作并设置目标命名空间和表名（如果未设置）
      Update update, Optional<String> namespace, Optional<String> tableName) { // Update操作对象、可选的命名空间、可选的表名
    UpdateBuilder.BuildableFromExisting builder = Update.newBuilder(update); // 从现有Update操作创建构建器，复制所有属性
    if (!update.forNamespace().isPresent() && namespace.isPresent()) { // 如果Update操作未设置命名空间且提供了命名空间参数
      builder = builder.namespace(namespace.get()); // 设置命名空间
    }
    if (!update.forTable().isPresent() && tableName.isPresent()) { // 如果Update操作未设置表名且提供了表名参数
      builder = builder.table(tableName.get()); // 设置表名
    }
    Update ret = builder.build(); // 构建新的Update操作对象
    checkIfTargetIsSet(ret); // 验证目标命名空间和表名已设置
    return ret; // 返回新构建的Update操作
  }

  private static void checkIfTargetIsSet(Operation operation) { // 检查操作是否已设置目标命名空间和表名
    if (!operation.forNamespace().isPresent() || !operation.forTable().isPresent()) { // 如果命名空间或表名未设置
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME.buildMessage(operation)); // 使用核心错误枚举构建错误消息
    }
  }

  public static boolean isSecondaryIndexSpecified(Selection selection, TableMetadata metadata) { // 检查选择条件是否指定了二级索引
    if (selection instanceof GetWithIndex || selection instanceof ScanWithIndex) { // 如果选择条件是使用索引的Get或Scan
      return true; // 返回true，表示使用了二级索引
    }

    // We need to keep this for backward compatibility. We will remove it in release 5.0.0. // 为了向后兼容性保留此逻辑，将在5.0.0版本移除
    List<Column<?>> columns = selection.getPartitionKey().getColumns(); // 获取分区键的列列表
    if (columns.size() == 1) { // 如果分区键只有一列
      String name = columns.get(0).getName(); // 获取列名
      return metadata.getSecondaryIndexNames().contains(name); // 检查该列是否是二级索引
    }

    return false; // 返回false，表示未使用二级索引
  }

  public static <T> Future<T> takeUninterruptibly(CompletionService<T> completionService) { // 从完成服务中获取结果，不可中断
    boolean interrupted = false; // 标记是否发生过中断
    try { // 开始try块
      while (true) { // 无限循环，直到获取到结果
        try { // 内层try块，捕获中断异常
          return completionService.take(); // 从完成服务中获取结果并返回
        } catch (InterruptedException e) { // 捕获中断异常
          interrupted = true; // 标记已发生中断
        }
      }
    } finally { // finally块，确保中断状态被恢复
      if (interrupted) { // 如果发生过中断
        Thread.currentThread().interrupt(); // 恢复当前线程的中断状态
      }
    }
  }

  /**
   * Return a fully qualified table name // 返回完全限定的表名
   *
   * @param namespace a namespace // 命名空间参数
   * @param table a table // 表名参数
   * @return a fully qualified table name // 返回格式为"namespace.table"的完全限定表名
   */
  public static String getFullTableName(String namespace, String table) { // 获取完全限定的表名
    return namespace + "." + table; // 拼接命名空间和表名，用点号分隔
  }

  /**
   * Converts {@code Column} to {@code Value}. // 将列对象转换为值对象
   *
   * @param column a column to convert // 要转换的列对象
   * @return a value converted from the column // 转换后的值对象
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本移除
   */
  @Deprecated // 标记为已弃用的方法
  public static Value<?> toValue(Column<?> column) { // 将列对象转换为值对象
    switch (column.getDataType()) { // 根据列的数据类型进行切换
      case BOOLEAN: // 如果是布尔类型
        return new BooleanValue(column.getName(), column.getBooleanValue()); // 创建布尔值对象
      case INT: // 如果是整型
        return new IntValue(column.getName(), column.getIntValue()); // 创建整型值对象
      case BIGINT: // 如果是长整型
        return new BigIntValue(column.getName(), column.getBigIntValue()); // 创建长整型值对象
      case FLOAT: // 如果是单精度浮点型
        return new FloatValue(column.getName(), column.getFloatValue()); // 创建单精度浮点值对象
      case DOUBLE: // 如果是双精度浮点型
        return new DoubleValue(column.getName(), column.getDoubleValue()); // 创建双精度浮点值对象
      case TEXT: // 如果是文本类型
        return new TextValue(column.getName(), column.getTextValue()); // 创建文本值对象
      case BLOB: // 如果是二进制大对象类型
        return new BlobValue(column.getName(), column.getBlobValue()); // 创建二进制大对象值对象
      case DATE: // 如果是日期类型
      case TIME: // 如果是时间类型
      case TIMESTAMP: // 如果是时间戳类型
      case TIMESTAMPTZ: // 如果是带时区的时间戳类型
        throw new UnsupportedOperationException( // 抛出不支持的操作异常
            "The type " + column.getDataType() + " is not supported"); // 指出不支持的数据类型
      default: // 默认情况
        throw new AssertionError(); // 抛出断言错误，表示不可能到达的分支
    }
  }

  /**
   * Converts {@code Value} to {@code Column}. // 将值对象转换为列对象
   *
   * @param value a value to convert // 要转换的值对象
   * @return a column converted from the value // 转换后的列对象
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本移除
   */
  @Deprecated // 标记为已弃用的方法
  public static Column<?> toColumn(Value<?> value) { // 将值对象转换为列对象
    switch (value.getDataType()) { // 根据值的数据类型进行切换
      case BOOLEAN: // 如果是布尔类型
        return BooleanColumn.of(value.getName(), value.getAsBoolean()); // 创建布尔列对象
      case INT: // 如果是整型
        return IntColumn.of(value.getName(), value.getAsInt()); // 创建整型列对象
      case BIGINT: // 如果是长整型
        return BigIntColumn.of(value.getName(), value.getAsLong()); // 创建长整型列对象
      case FLOAT: // 如果是单精度浮点型
        return FloatColumn.of(value.getName(), value.getAsFloat()); // 创建单精度浮点列对象
      case DOUBLE: // 如果是双精度浮点型
        return DoubleColumn.of(value.getName(), value.getAsDouble()); // 创建双精度浮点列对象
      case TEXT: // 如果是文本类型
        return TextColumn.of(value.getName(), value.getAsString().orElse(null)); // 创建文本列对象，值可能为null
      case BLOB: // 如果是二进制大对象类型
        return BlobColumn.of(value.getName(), value.getAsBytes().orElse(null)); // 创建二进制大对象列对象，值可能为null
      default: // 默认情况
        throw new AssertionError(); // 抛出断言错误，表示不可能到达的分支
    }
  }

  public static void checkUpdate(Update update) { // 检查更新操作的合法性
    // check if the condition is UpdateIf // 检查条件是否为UpdateIf类型
    update // 获取更新操作
        .getCondition() // 获取条件表达式
        .ifPresent( // 如果条件存在
            c -> { // 执行lambda表达式
              if (!(c instanceof UpdateIf) && !(c instanceof UpdateIfExists)) { // 如果条件既不是UpdateIf也不是UpdateIfExists
                throw new IllegalArgumentException( // 抛出非法参数异常
                    CoreError.OPERATION_CHECK_ERROR_CONDITION.buildMessage(update)); // 使用核心错误枚举构建错误消息
              }
            });
  }

  public static Get copyAndPrepareForDynamicFiltering(Get get) { // 复制Get操作并为动态过滤做准备
    GetBuilder.BuildableGetOrGetWithIndexFromExisting builder = Get.newBuilder(get); // 从现有Get操作创建构建器，复制所有属性
    List<String> projections = get.getProjections(); // 获取投影列列表
    if (!projections.isEmpty()) { // 如果投影列不为空
      // Add columns in conditions into projections to use them in dynamic filtering // 将条件中使用的列添加到投影中，以便在动态过滤中使用
      for (String columnName : getColumnNamesUsedIn(get.getConjunctions())) { // 遍历连接条件中使用的所有列名
        if (!projections.contains(columnName)) { // 如果投影列中不包含该列名
          builder = builder.projection(columnName); // 将该列添加到投影中
        }
      }
    }
    return builder.build(); // 构建并返回新的Get操作
  }

  public static Scan copyAndPrepareForDynamicFiltering(Scan scan) { // 复制Scan操作并为动态过滤做准备
    // Ignore limit to control it during dynamic filtering // 忽略限制，以便在动态过滤期间控制它
    ScanBuilder.BuildableScanOrScanAllFromExisting builder = Scan.newBuilder(scan).limit(0); // 从现有Scan操作创建构建器，复制所有属性并将限制设为0
    List<String> projections = scan.getProjections(); // 获取投影列列表
    if (!projections.isEmpty()) { // 如果投影列不为空
      // Add columns in conditions into projections to use them in dynamic filtering // 将条件中使用的列添加到投影中，以便在动态过滤中使用
      for (String columnName : getColumnNamesUsedIn(scan.getConjunctions())) { // 遍历连接条件中使用的所有列名
        if (!projections.contains(columnName)) { // 如果投影列中不包含该列名
          builder = builder.projection(columnName); // 将该列添加到投影中
        }
      }
    }
    return builder.build(); // 构建并返回新的Scan操作
  }

  private static Set<String> getColumnNamesUsedIn(Set<Conjunction> conjunctions) { // 获取连接条件中使用的所有列名
    Set<String> columns = new HashSet<>(); // 创建哈希集合用于存储列名
    conjunctions.forEach( // 遍历每个连接条件
        conjunction -> // 对每个连接条件执行
            conjunction // 获取连接条件
                .getConditions() // 获取条件列表
                .forEach(condition -> columns.add(condition.getColumn().getName()))); // 将每个条件中的列名添加到集合中
    return columns; // 返回列名集合
  }

  public static boolean columnsMatchAnyOfConjunctions( // 检查列是否匹配任何连接条件
      Map<String, Column<?>> columns, Set<Conjunction> conjunctions) { // 列映射、连接条件集合
    for (Conjunction conjunction : conjunctions) { // 遍历每个连接条件
      boolean allMatched = true; // 标记是否所有条件都匹配
      for (ConditionalExpression condition : conjunction.getConditions()) { // 遍历连接条件中的每个条件表达式
        if (!columns.containsKey(condition.getColumn().getName()) // 如果列映射中不包含该列名
            || !columnMatchesCondition(columns.get(condition.getColumn().getName()), condition)) { // 或者列不匹配条件
          allMatched = false; // 标记为不匹配
          break; // 跳出内层循环
        }
      }
      if (allMatched) { // 如果所有条件都匹配
        return true; // 返回true，表示匹配成功
      }
    }
    return false; // 返回false，表示没有匹配的连接条件
  }

  @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
  private static <T> boolean columnMatchesCondition( // 检查列是否匹配条件表达式
      Column<T> column, ConditionalExpression condition) { // 列对象、条件表达式
    assert column.getClass() == condition.getColumn().getClass(); // 断言列和条件中的列类型相同
    switch (condition.getOperator()) { // 根据条件操作符进行切换
      case EQ: // 如果是等于操作符
      case IS_NULL: // 如果是IS NULL操作符
        return column.equals(condition.getColumn()); // 比较列是否等于条件中的列
      case NE: // 如果是不等于操作符
      case IS_NOT_NULL: // 如果是IS NOT NULL操作符
        return !column.equals(condition.getColumn()); // 比较列是否不等于条件中的列
      case GT: // 如果是大于操作符
        return column.compareTo((Column<T>) condition.getColumn()) > 0; // 比较列是否大于条件中的列
      case GTE: // 如果是大于等于操作符
        return column.compareTo((Column<T>) condition.getColumn()) >= 0; // 比较列是否大于等于条件中的列
      case LT: // 如果是小于操作符
        return column.compareTo((Column<T>) condition.getColumn()) < 0; // 比较列是否小于条件中的列
      case LTE: // 如果是小于等于操作符
        return column.compareTo((Column<T>) condition.getColumn()) <= 0; // 比较列是否小于等于条件中的列
      case LIKE: // 如果是LIKE操作符
      case NOT_LIKE: // 如果是NOT LIKE操作符
        // assert condition instanceof LikeExpression; // 断言条件是LIKE表达式（已注释）
        return stringMatchesLikeExpression(column.getTextValue(), (LikeExpression) condition); // 检查字符串是否匹配LIKE表达式
      default: // 默认情况
        throw new AssertionError("Unknown operator: " + condition.getOperator()); // 抛出断言错误，表示未知的操作符
    }
  }

  @VisibleForTesting // 标记为测试可见的方法
  static boolean stringMatchesLikeExpression(String value, LikeExpression likeExpression) { // 检查字符串是否匹配LIKE表达式
    String escape = likeExpression.getEscape(); // 获取转义字符
    String regexPattern = // 创建正则表达式模式
        convertRegexPatternFrom( // 从LIKE模式转换
            likeExpression.getTextValue(), escape.isEmpty() ? null : escape.charAt(0)); // 传入LIKE模式和转义字符（如果存在）
    if (likeExpression.getOperator().equals(Operator.LIKE)) { // 如果操作符是LIKE
      return value != null && Pattern.compile(regexPattern).matcher(value).matches(); // 检查值是否匹配正则表达式
    } else { // 如果操作符是NOT LIKE
      return value != null && !Pattern.compile(regexPattern).matcher(value).matches(); // 检查值是否不匹配正则表达式
    }
  }

  /**
   * Convert SQL 'like' pattern to a Java regular expression. Underscores (_) are converted to '.' // 将SQL LIKE模式转换为Java正则表达式，下划线转换为点号
   * and percent signs (%) are converted to '.*', other characters are quoted literally. If an // 百分号转换为.*，其他字符按字面引用。如果指定了
   * escape character specified, escaping is done for '_', '%', and the escape character itself. // 转义字符，则对'_'、'%'和转义字符本身进行转义
   * Although we validate the pattern when constructing {@code LikeExpression}, we will assert it // 虽然在构建LikeExpression时验证了模式，但我们会断言它
   * just in case. This method is implemented referencing the following Spark SQL implementation. // 以防万一。此方法的实现参考了以下Spark SQL实现
   * https://github.com/apache/spark/blob/a8eadebd686caa110c4077f4199d11e797146dc5/sql/catalyst/src/main/scala/org/apache/spark/sql/catalyst/util/StringUtils.scala // Spark SQL实现链接
   *
   * @param likePattern a SQL LIKE pattern to convert // 要转换的SQL LIKE模式
   * @param escape an escape character. // 转义字符
   * @return the equivalent Java regular expression of the given pattern // 给定模式的等效Java正则表达式
   */
  private static String convertRegexPatternFrom(String likePattern, @Nullable Character escape) { // 将SQL LIKE模式转换为Java正则表达式
    assert likePattern != null : "LIKE pattern must not be null"; // 断言LIKE模式不为null

    StringBuilder out = new StringBuilder(); // 创建字符串构建器用于构建正则表达式
    char[] chars = likePattern.toCharArray(); // 将LIKE模式转换为字符数组
    for (int i = 0; i < chars.length; i++) { // 遍历每个字符
      char c = chars[i]; // 获取当前字符
      if (escape != null && c == escape && i + 1 < chars.length) { // 如果存在转义字符且当前字符是转义字符且不是最后一个字符
        char nextChar = chars[++i]; // 获取下一个字符并递增索引
        if (nextChar == '_' || nextChar == '%') { // 如果下一个字符是下划线或百分号
          out.append(Pattern.quote(Character.toString(nextChar))); // 将字符按字面引用添加到输出
        } else if (nextChar == escape) { // 如果下一个字符是转义字符本身
          out.append(Pattern.quote(Character.toString(nextChar))); // 将转义字符按字面引用添加到输出
        } else { // 其他情况
          throw new AssertionError("LIKE pattern must not include only escape character"); // 抛出断言错误，表示LIKE模式不能只包含转义字符
        }
      } else if (escape != null && c == escape) { // 如果存在转义字符且当前字符是转义字符且是最后一个字符
        throw new AssertionError("LIKE pattern must not end with escape character"); // 抛出断言错误，表示LIKE模式不能以转义字符结尾
      } else if (c == '_') { // 如果当前字符是下划线
        out.append("."); // 添加点号，匹配任意单个字符
      } else if (c == '%') { // 如果当前字符是百分号
        out.append(".*"); // 添加.*，匹配任意多个字符
      } else { // 其他情况
        out.append(Pattern.quote(Character.toString(c))); // 将字符按字面引用添加到输出
      }
    }

    return "(?s)" + out; // 返回正则表达式，(?s)启用dotall模式，使点号匹配换行符
  }

  public static Key getPartitionKey(Result result, TableMetadata metadata) { // 从结果中获取分区键
    Optional<Key> key = getKey(result.getColumns(), metadata.getPartitionKeyNames()); // 调用getKey方法获取分区键
    assert key.isPresent(); // 断言键存在
    return key.get(); // 返回分区键
  }

  public static Optional<Key> getClusteringKey(Result result, TableMetadata metadata) { // 从结果中获取聚类键
    return getKey(result.getColumns(), metadata.getClusteringKeyNames()); // 调用getKey方法获取聚类键
  }

  private static Optional<Key> getKey(Map<String, Column<?>> columns, LinkedHashSet<String> names) { // 从列映射中获取指定名称的键
    if (names.isEmpty()) { // 如果名称集合为空
      return Optional.empty(); // 返回空的Optional
    }
    Key.Builder builder = Key.newBuilder(); // 创建键构建器
    for (String name : names) { // 遍历每个名称
      Column<?> column = columns.get(name); // 从列映射中获取对应名称的列
      if (column == null) { // 如果列不存在
        throw new IllegalStateException(CoreError.COLUMN_NOT_FOUND.buildMessage(name)); // 抛出非法状态异常，表示列未找到
      }
      builder.add(column); // 将列添加到键构建器中
    }
    return Optional.of(builder.build()); // 返回构建的键的Optional包装
  }
}