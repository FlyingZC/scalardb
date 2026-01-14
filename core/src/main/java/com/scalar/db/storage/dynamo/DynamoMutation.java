package com.scalar.db.storage.dynamo;

import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/** A utility class for a mutation */ // DynamoDB变更操作的实用工具类，用于封装ScalarDB的Mutation操作并转换为DynamoDB的表达式和绑定参数
@Immutable // 标记该类为不可变类，确保线程安全
public class DynamoMutation extends DynamoOperation { // 继承自DynamoOperation，专门处理DynamoDB的变更操作（Put、Update、Delete等）

  DynamoMutation(Mutation mutation, TableMetadata metadata) { // 构造函数，接收ScalarDB的Mutation对象和表元数据，初始化DynamoDB变更操作
    super(mutation, metadata); // 调用父类DynamoOperation的构造函数，保存mutation和metadata信息
  } // 构造函数结束

  @Nonnull // 注解表示返回值不能为null
  public String getIfNotExistsCondition() { // 生成PutIfNotExists条件表达式，确保记录不存在时才执行插入
    List<String> expressions = new ArrayList<>(); // 创建条件表达式列表，用于存储多个条件子句
    expressions.add("attribute_not_exists(" + PARTITION_KEY + ")"); // 添加分区键不存在的条件，DynamoDB使用attribute_not_exists函数判断属性是否存在
    if (getOperation().getClusteringKey().isPresent()) { // 检查操作对象是否包含聚类键（ClusteringKey）
      expressions.add("attribute_not_exists(" + CLUSTERING_KEY + ")"); // 如果存在聚类键，添加聚类键不存在的条件
    } // 条件判断结束

    return String.join(" AND ", expressions); // 将所有条件用AND连接，生成完整的条件表达式字符串
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public String getIfExistsCondition() { // 生成PutIfExists条件表达式，确保记录存在时才执行更新
    List<String> expressions = new ArrayList<>(); // 创建条件表达式列表，用于存储多个条件子句
    expressions.add("attribute_exists(" + PARTITION_KEY + ")"); // 添加分区键存在的条件，DynamoDB使用attribute_exists函数判断属性是否存在
    if (getOperation().getClusteringKey().isPresent()) { // 检查操作对象是否包含聚类键（ClusteringKey）
      expressions.add("attribute_exists(" + CLUSTERING_KEY + ")"); // 如果存在聚类键，添加聚类键存在的条件
    } // 条件判断结束

    return String.join(" AND ", expressions); // 将所有条件用AND连接，生成完整的条件表达式字符串
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public String getCondition() { // 获取Mutation的自定义条件表达式，将ScalarDB的条件转换为DynamoDB的条件表达式
    ConditionExpressionBuilder builder = // 创建条件表达式构建器，用于将ScalarDB条件转换为DynamoDB格式
        new ConditionExpressionBuilder(CONDITION_COLUMN_NAME_ALIAS, CONDITION_VALUE_ALIAS); // 使用条件列名别名和值别名初始化构建器，避免列名冲突
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作的Mutation对象
    mutation.getCondition().ifPresent(c -> c.accept(builder)); // 如果Mutation包含条件，则使用访问者模式将条件传递给构建器进行转换

    return builder.build(); // 返回构建好的DynamoDB条件表达式字符串
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public String getUpdateExpression() { // 获取DynamoDB的UpdateExpression，不包含键字段，用于更新非键列
    return getUpdateExpression(false); // 调用私有方法，传入false表示不包含键字段
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public String getUpdateExpressionWithKey() { // 获取包含键字段的DynamoDB UpdateExpression，用于完整更新操作
    return getUpdateExpression(true); // 调用私有方法，传入true表示包含键字段
  } // 方法结束

  private String getUpdateExpression(boolean withKey) { // 私有方法，根据withKey参数生成UpdateExpression，withKey为true时包含键字段
    Put put = (Put) getOperation(); // 获取当前操作的Put对象，UpdateExpression主要用于Put操作
    List<String> expressions = new ArrayList<>(); // 创建表达式列表，用于存储SET子句的各个赋值表达式
    int i = 0; // 初始化计数器，用于生成列名和值的别名索引

    if (withKey) { // 如果需要包含键字段
      for (Column<?> unusedKey : put.getPartitionKey().getColumns()) { // 遍历分区键的所有列
        expressions.add(COLUMN_NAME_ALIAS + i + " = " + VALUE_ALIAS + i); // 生成SET表达式，使用别名格式（如#c0 = :v0）
        i++; // 递增计数器，为下一个列生成新的别名索引
      } // 分区键遍历结束
      if (put.getClusteringKey().isPresent()) { // 检查是否存在聚类键
        for (Column<?> unusedKey : put.getClusteringKey().get().getColumns()) { // 遍历聚类键的所有列
          expressions.add(COLUMN_NAME_ALIAS + i + " = " + VALUE_ALIAS + i); // 生成SET表达式，使用别名格式
          i++; // 递增计数器
        } // 聚类键遍历结束
      } // 聚类键检查结束
    } // withKey条件结束

    for (String unusedName : put.getColumns().keySet()) { // 遍历Put操作中的所有非键列
      expressions.add(COLUMN_NAME_ALIAS + i + " = " + VALUE_ALIAS + i); // 为每个列生成SET表达式
      i++; // 递增计数器
    } // 非键列遍历结束

    return "SET " + String.join(", ", expressions); // 将所有SET表达式用逗号连接，并添加SET关键字，生成完整的UpdateExpression
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public Map<String, String> getColumnMap() { // 获取列名映射，不包含键字段，用于将别名映射到实际的列名
    return getColumnMap(false); // 调用私有方法，传入false表示不包含键字段
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public Map<String, String> getColumnMapWithKey() { // 获取包含键字段的列名映射
    return getColumnMap(true); // 调用私有方法，传入true表示包含键字段
  } // 方法结束

  private Map<String, String> getColumnMap(boolean withKey) { // 私有方法，根据withKey参数生成列名映射表
    Put put = (Put) getOperation(); // 获取当前操作的Put对象
    Map<String, String> columnMap = new HashMap<>(); // 创建列名映射表，键是别名（如#c0），值是实际列名
    int i = 0; // 初始化计数器，用于生成别名索引

    if (withKey) { // 如果需要包含键字段
      for (Column<?> key : put.getPartitionKey().getColumns()) { // 遍历分区键的所有列
        columnMap.put(COLUMN_NAME_ALIAS + i, key.getName()); // 将别名映射到实际的分区键列名
        i++; // 递增计数器
      } // 分区键遍历结束
      if (put.getClusteringKey().isPresent()) { // 检查是否存在聚类键
        for (Column<?> key : put.getClusteringKey().get().getColumns()) { // 遍历聚类键的所有列
          columnMap.put(COLUMN_NAME_ALIAS + i, key.getName()); // 将别名映射到实际的聚类键列名
          i++; // 递增计数器
        } // 聚类键遍历结束
      } // 聚类键检查结束
    } // withKey条件结束

    for (String name : put.getColumns().keySet()) { // 遍历Put操作中的所有非键列
      columnMap.put(COLUMN_NAME_ALIAS + i, name); // 将别名映射到实际的非键列名
      i++; // 递增计数器
    } // 非键列遍历结束

    return columnMap; // 返回列名映射表
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public Map<String, String> getConditionColumnMap() { // 获取条件表达式的列名映射表，将条件列的别名映射到实际列名
    Map<String, String> ret = new HashMap<>(); // 创建映射表，键是条件列别名，值是实际列名
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作的Mutation对象
    if (mutation.getCondition().isPresent()) { // 检查Mutation是否包含条件
      int index = 0; // 初始化索引，用于生成条件列别名
      for (ConditionalExpression expression : mutation.getCondition().get().getExpressions()) { // 遍历条件表达式列表
        ret.put(CONDITION_COLUMN_NAME_ALIAS + index, expression.getColumn().getName()); // 将条件列别名映射到实际列名
        index++; // 递增索引
      } // 条件表达式遍历结束
    } // 条件检查结束
    return ret; // 返回条件列名映射表
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public Map<String, AttributeValue> getConditionBindMap() { // 获取条件表达式的值绑定映射表，将条件值别名映射到DynamoDB的AttributeValue对象
    ValueBinder binder = new ValueBinder(CONDITION_VALUE_ALIAS); // 创建值绑定器，使用条件值别名前缀
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作的Mutation对象
    mutation
        .getCondition() // 获取Mutation的条件（Optional类型）
        .ifPresent(c -> c.getExpressions().forEach(e -> e.getColumn().accept(binder))); // 如果条件存在，遍历所有条件表达式，使用访问者模式将列值绑定到binder

    return binder.build(); // 返回构建好的值绑定映射表，键是值别名，值是AttributeValue对象
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public Map<String, AttributeValue> getValueBindMap() { // 获取操作值的绑定映射表，不包含键字段
    return getValueBindMap(false); // 调用私有方法，传入false表示不包含键字段
  } // 方法结束

  @Nonnull // 注解表示返回值不能为null
  public Map<String, AttributeValue> getValueBindMapWithKey() { // 获取包含键字段的操作值绑定映射表
    return getValueBindMap(true); // 调用私有方法，传入true表示包含键字段
  } // 方法结束

  private Map<String, AttributeValue> getValueBindMap(boolean withKey) { // 私有方法，根据withKey参数生成值绑定映射表
    ValueBinder binder = new ValueBinder(VALUE_ALIAS); // 创建值绑定器，使用值别名前缀
    Put put = (Put) getOperation(); // 获取当前操作的Put对象

    if (withKey) { // 如果需要包含键字段
      put.getPartitionKey().getColumns().forEach(c -> c.accept(binder)); // 遍历分区键的所有列，使用访问者模式将列值绑定到binder
      put.getClusteringKey().ifPresent(k -> k.getColumns().forEach(c -> c.accept(binder))); // 如果存在聚类键，遍历其所有列并绑定值
    } // withKey条件结束

    put.getColumns().values().forEach(c -> c.accept(binder)); // 遍历Put操作中的所有非键列，使用访问者模式将列值绑定到binder

    return binder.build(); // 返回构建好的值绑定映射表，键是值别名，值是AttributeValue对象
  } // 方法结束
} // 类定义结束