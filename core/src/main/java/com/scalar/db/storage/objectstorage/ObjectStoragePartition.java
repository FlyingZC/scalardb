package com.scalar.db.storage.objectstorage; // 声明包名，表示该类属于objectstorage存储实现包

import com.fasterxml.jackson.annotation.JsonCreator; // 导入Jackson注解，用于指定JSON反序列化时使用的构造函数
import com.fasterxml.jackson.annotation.JsonProperty; // 导入Jackson注解，用于指定JSON属性与Java字段的映射
import com.fasterxml.jackson.core.type.TypeReference; // 导入Jackson类型引用类，用于处理泛型类型的序列化/反序列化
import com.google.common.annotations.VisibleForTesting; // 导入Google Guava注解，标记仅对测试可见的方法
import com.google.common.collect.Ordering; // 导入Google Guava排序工具类，用于比较操作
import com.scalar.db.api.ConditionalExpression; // 导入条件表达式接口，用于定义条件判断逻辑
import com.scalar.db.api.Delete; // 导入删除操作类，表示删除记录的操作
import com.scalar.db.api.DeleteIf; // 导入条件删除接口，表示带条件的删除操作
import com.scalar.db.api.DeleteIfExists; // 导入存在即删除接口，表示仅当记录存在时删除
import com.scalar.db.api.Put; // 导入插入/更新操作类，表示插入或更新记录的操作
import com.scalar.db.api.PutIf; // 导入条件插入/更新接口，表示带条件的插入或更新操作
import com.scalar.db.api.PutIfExists; // 导入存在即更新接口，表示仅当记录存在时更新
import com.scalar.db.api.PutIfNotExists; // 导入不存在即插入接口，表示仅当记录不存在时插入
import com.scalar.db.api.TableMetadata; // 导入表元数据类，包含表的列定义和约束信息
import com.scalar.db.common.CoreError; // 导入核心错误枚举，定义了各种错误类型
import com.scalar.db.exception.storage.NoMutationException; // 导入无变更异常，表示操作未对数据产生任何变更
import com.scalar.db.io.Column; // 导入列接口，表示数据库中的一列数据
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的静态分析警告
import java.util.Collections; // 导入Java集合工具类，提供不可修改集合等实用方法
import java.util.HashMap; // 导入HashMap实现，用于存储键值对映射
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射集合
import java.util.Optional; // 导入Optional类，用于包装可能为null的值
import javax.annotation.Nullable; // 导入可空注解，标记参数或返回值可能为null

@SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：表示有意暴露内部可变状态
public class ObjectStoragePartition { // 对象存储分区类，用于管理一个分区内的所有记录，支持序列化和条件操作
  private final Map<String, ObjectStorageRecord> records; // 存储分区内的所有记录，键为记录ID，值为记录对象，使用final保证引用不可变

  @JsonCreator // 标记为JSON反序列化的构造函数，Jackson将使用此构造函数创建对象实例
  public ObjectStoragePartition( // 构造函数，用于创建对象存储分区实例，支持从JSON反序列化
      @JsonProperty("records") @Nullable Map<String, ObjectStorageRecord> records) { // records参数：从JSON反序列化的记录映射，可能为null
    this.records = records != null ? records : new HashMap<>(); // 如果传入的records不为null则使用，否则创建新的空HashMap
  } // 构造函数结束

  public static ObjectStoragePartition deserialize(String serializedObject) { // 静态方法：将序列化字符串反序列化为ObjectStoragePartition对象
    return Serializer.deserialize(serializedObject, new TypeReference<ObjectStoragePartition>() {}); // 调用Serializer工具类进行反序列化，使用TypeReference处理泛型类型信息
  } // 反序列化方法结束

  public static String getObjectKey(String namespaceName, String tableName, String partitionKey) { // 静态方法：生成对象存储的对象键，用于唯一标识一个分区
    return ObjectStorageUtils.getObjectKey(namespaceName, tableName, partitionKey); // 委托给ObjectStorageUtils工具类生成标准格式的对象键
  } // 对象键生成方法结束

  public String serialize() { // 实例方法：将当前分区对象序列化为字符串，用于持久化存储
    return Serializer.serialize(this); // 调用Serializer工具类将当前对象序列化为字符串格式
  } // 序列化方法结束

  public Map<String, ObjectStorageRecord> getRecords() { // 获取分区内的所有记录，返回不可修改的视图
    return Collections.unmodifiableMap(records); // 返回records的不可修改包装，防止外部直接修改内部数据
  } // 获取记录方法结束

  public Optional<ObjectStorageRecord> getRecord(String recordId) { // 根据记录ID获取记录，返回Optional包装以处理可能不存在的情况
    return Optional.ofNullable(records.get(recordId)); // 从records映射中获取记录，并用Optional包装，避免NPE
  } // 获取单条记录方法结束

  public boolean isEmpty() { // 判断分区是否为空，即是否包含任何记录
    return records.isEmpty(); // 返回records映射是否为空的结果
  } // 判断空方法结束

  public void applyPut(Put put, TableMetadata tableMetadata) throws NoMutationException { // 应用Put操作到分区，根据条件执行插入或更新，可能抛出无变更异常
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, tableMetadata); // 创建对象存储变更对象，封装Put操作和表元数据
    if (!put.getCondition().isPresent()) { // 如果Put操作没有条件，执行无条件插入或更新
      ObjectStorageRecord existingRecord = records.get(mutation.getRecordId()); // 获取已存在的记录，可能为null
      if (existingRecord == null) { // 如果记录不存在，执行插入操作
        records.put(mutation.getRecordId(), mutation.makeRecord()); // 使用mutation创建新记录并插入到records中
      } else { // 如果记录已存在，执行更新操作
        records.put(mutation.getRecordId(), mutation.makeRecord(existingRecord)); // 使用mutation基于现有记录创建更新后的记录
      } // if-else分支结束
    } else if (put.getCondition().get() instanceof PutIfNotExists) { // 如果条件是PutIfNotExists（不存在即插入）
      if (records.containsKey(mutation.getRecordId())) { // 检查记录是否已存在
        throw new NoMutationException( // 如果记录已存在，抛出无变更异常
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(put)); // 使用核心错误枚举构建错误消息，并关联Put操作
      } // 检查结束
      records.put(mutation.getRecordId(), mutation.makeRecord()); // 记录不存在，创建新记录并插入
    } else if (put.getCondition().get() instanceof PutIfExists) { // 如果条件是PutIfExists（存在即更新）
      ObjectStorageRecord existingRecord = records.get(mutation.getRecordId()); // 获取已存在的记录
      if (existingRecord == null) { // 如果记录不存在
        throw new NoMutationException( // 抛出无变更异常
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(put)); // 使用核心错误枚举构建错误消息
      } // 检查结束
      records.put(mutation.getRecordId(), mutation.makeRecord(existingRecord)); // 记录存在，执行更新操作
    } else { // 其他条件类型，应该是PutIf（带条件更新）
      assert put.getCondition().get() instanceof PutIf; // 断言条件是PutIf类型
      if (!records.containsKey(mutation.getRecordId())) { // 检查记录是否存在
        throw new NoMutationException( // 如果记录不存在，抛出无变更异常
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(put)); // 使用核心错误枚举构建错误消息
      } // 检查结束
      ObjectStorageRecord existingRecord = records.get(mutation.getRecordId()); // 获取已存在的记录
      if (areConditionsMet( // 检查条件是否满足
          existingRecord, put.getCondition().get().getExpressions(), tableMetadata)) { // 传入现有记录、条件表达式列表和表元数据
        records.put(mutation.getRecordId(), mutation.makeRecord(existingRecord)); // 条件满足，执行更新操作
        return; // 更新成功，直接返回
      } // 条件检查结束
      throw new NoMutationException( // 条件不满足，抛出无变更异常
          CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(put)); // 使用核心错误枚举构建错误消息
    } // 条件分支结束
  } // applyPut方法结束

  public void applyDelete(Delete delete, TableMetadata tableMetadata) throws NoMutationException { // 应用Delete操作到分区，根据条件执行删除，可能抛出无变更异常
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, tableMetadata); // 创建对象存储变更对象，封装Delete操作和表元数据
    if (!delete.getCondition().isPresent()) { // 如果Delete操作没有条件，执行无条件删除
      records.remove(mutation.getRecordId()); // 从records中移除指定ID的记录
    } else if (delete.getCondition().get() instanceof DeleteIfExists) { // 如果条件是DeleteIfExists（存在即删除）
      if (!records.containsKey(mutation.getRecordId())) { // 检查记录是否存在
        throw new NoMutationException( // 如果记录不存在，抛出无变更异常
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(delete)); // 使用核心错误枚举构建错误消息，并关联Delete操作
      } // 检查结束
      records.remove(mutation.getRecordId()); // 记录存在，执行删除操作
    } else { // 其他条件类型，应该是DeleteIf（带条件删除）
      assert delete.getCondition().get() instanceof DeleteIf; // 断言条件是DeleteIf类型
      if (!records.containsKey(mutation.getRecordId())) { // 检查记录是否存在
        throw new NoMutationException( // 如果记录不存在，抛出无变更异常
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(delete)); // 使用核心错误枚举构建错误消息
      } // 检查结束
      ObjectStorageRecord existingRecord = records.get(mutation.getRecordId()); // 获取已存在的记录
      if (areConditionsMet( // 检查条件是否满足
          existingRecord, delete.getCondition().get().getExpressions(), tableMetadata)) { // 传入现有记录、条件表达式列表和表元数据
        records.remove(mutation.getRecordId()); // 条件满足，执行删除操作
        return; // 删除成功，直接返回
      } // 条件检查结束
      throw new NoMutationException( // 条件不满足，抛出无变更异常
          CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(delete)); // 使用核心错误枚举构建错误消息
    } // 条件分支结束
  } // applyDelete方法结束

  @VisibleForTesting // 标记为仅对测试可见的方法
  protected void putRecord(String recordId, ObjectStorageRecord record) { // 测试辅助方法：直接向分区中插入记录
    records.put(recordId, record); // 将记录插入到records映射中
  } // putRecord方法结束

  @VisibleForTesting // 标记为仅对测试可见的方法
  protected boolean areConditionsMet( // 测试辅助方法：检查记录是否满足所有条件表达式
      ObjectStorageRecord record, List<ConditionalExpression> expressions, TableMetadata metadata) { // 参数：要检查的记录、条件表达式列表、表元数据
    for (ConditionalExpression expression : expressions) { // 遍历所有条件表达式
      Column<?> expectedColumn = expression.getColumn(); // 获取条件表达式中期望的列值
      Column<?> actualColumn = // 从记录中获取实际的列值，并进行类型转换
          ColumnValueMapper.convert( // 使用ColumnValueMapper将记录值转换为Column对象
              record.getValues().get(expectedColumn.getName()), // 从记录的值映射中获取指定列名的值
              expectedColumn.getName(), // 列名
              metadata.getColumnDataType(expectedColumn.getName())); // 从表元数据中获取该列的数据类型
      switch (expression.getOperator()) { // 根据条件运算符类型进行判断
        case EQ: // 等于运算符
          if (actualColumn.hasNullValue()) { // 如果实际值为null
            return false; // null不等于任何值，返回false
          } // null检查结束
          if (Ordering.natural().compare(actualColumn, expectedColumn) != 0) { // 使用自然排序比较实际值和期望值
            return false; // 如果不相等，返回false
          } // 相等性检查结束
          break; // 等于运算符处理完成
        case NE: // 不等于运算符
          if (actualColumn.hasNullValue()) { // 如果实际值为null
            return false; // null不等于任何值，返回false
          } // null检查结束
          if (Ordering.natural().compare(actualColumn, expectedColumn) == 0) { // 使用自然排序比较实际值和期望值
            return false; // 如果相等，返回false
          } // 不等性检查结束
          break; // 不等于运算符处理完成
        case GT: // 大于运算符
          if (actualColumn.hasNullValue()) { // 如果实际值为null
            return false; // null不能参与比较，返回false
          } // null检查结束
          if (Ordering.natural().compare(actualColumn, expectedColumn) <= 0) { // 使用自然排序比较实际值和期望值
            return false; // 如果实际值不大于期望值，返回false
          } // 大于性检查结束
          break; // 大于运算符处理完成
        case GTE: // 大于等于运算符
          if (actualColumn.hasNullValue()) { // 如果实际值为null
            return false; // null不能参与比较，返回false
          } // null检查结束
          if (Ordering.natural().compare(actualColumn, expectedColumn) < 0) { // 使用自然排序比较实际值和期望值
            return false; // 如果实际值小于期望值，返回false
          } // 大于等于性检查结束
          break; // 大于等于运算符处理完成
        case LT: // 小于运算符
          if (actualColumn.hasNullValue()) { // 如果实际值为null
            return false; // null不能参与比较，返回false
          } // null检查结束
          if (Ordering.natural().compare(actualColumn, expectedColumn) >= 0) { // 使用自然排序比较实际值和期望值
            return false; // 如果实际值不小于期望值，返回false
          } // 小于性检查结束
          break; // 小于运算符处理完成
        case LTE: // 小于等于运算符
          if (actualColumn.hasNullValue()) { // 如果实际值为null
            return false; // null不能参与比较，返回false
          } // null检查结束
          if (Ordering.natural().compare(actualColumn, expectedColumn) > 0) { // 使用自然排序比较实际值和期望值
            return false; // 如果实际值大于期望值，返回false
          } // 小于等于性检查结束
          break; // 小于等于运算符处理完成
        case IS_NULL: // 为null运算符
          if (!actualColumn.hasNullValue()) { // 检查实际值是否为null
            return false; // 如果实际值不为null，返回false
          } // null检查结束
          break; // 为null运算符处理完成
        case IS_NOT_NULL: // 不为null运算符
          if (actualColumn.hasNullValue()) { // 检查实际值是否为null
            return false; // 如果实际值为null，返回false
          } // null检查结束
          break; // 不为null运算符处理完成
        case LIKE: // LIKE运算符（模糊匹配）
        case NOT_LIKE: // NOT_LIKE运算符（不模糊匹配）
        default: // 默认分支
          throw new AssertionError("Unsupported operator"); // 抛出断言错误，表示不支持该运算符
      } // switch语句结束
    } // for循环结束
    return true; // 所有条件表达式都满足，返回true
  } // areConditionsMet方法结束
} // ObjectStoragePartition类定义结束