package com.scalar.db.storage.dynamo; // DynamoDB存储实现的包路径

import com.scalar.db.api.DeleteIf; // 导入DeleteIf条件接口
import com.scalar.db.api.DeleteIfExists; // 导入DeleteIfExists条件接口
import com.scalar.db.api.Mutation; // 导入Mutation变异操作基类
import com.scalar.db.api.Put; // 导入Put插入/更新操作类
import com.scalar.db.api.PutIf; // 导入PutIf条件接口
import com.scalar.db.api.PutIfExists; // 导入PutIfExists条件接口
import com.scalar.db.api.PutIfNotExists; // 导入PutIfNotExists条件接口
import com.scalar.db.api.TableMetadata; // 导入表元数据类
import com.scalar.db.common.CoreError; // 导入核心错误定义
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.storage.NoMutationException; // 导入无变异应用异常
import com.scalar.db.exception.storage.RetriableExecutionException; // 导入可重试执行异常
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解
import java.util.ArrayList; // 导入ArrayList集合类
import java.util.List; // 导入List接口
import java.util.Map; // 导入Map接口
import java.util.Optional; // 导入Optional容器类
import java.util.stream.Collectors; // 导入流收集器
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解
import software.amazon.awssdk.services.dynamodb.DynamoDbClient; // 导入DynamoDB客户端
import software.amazon.awssdk.services.dynamodb.model.AttributeValue; // 导入属性值类
import software.amazon.awssdk.services.dynamodb.model.CancellationReason; // 导入取消原因类
import software.amazon.awssdk.services.dynamodb.model.Delete; // 导入删除操作类
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException; // 导入DynamoDB异常
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem; // 导入事务写入项类
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest; // 导入事务写入请求类
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException; // 导入事务取消异常
import software.amazon.awssdk.services.dynamodb.model.Update; // 导入更新操作类

/**
 * A handler for a batch // 批量操作处理器，负责处理DynamoDB的批量写入操作
 *
 * @author Yuji Ito
 */
@ThreadSafe // 标记该类为线程安全的
public class BatchHandler { // 批量操作处理器类，用于处理DynamoDB的批量写入事务
  private final DynamoDbClient client; // DynamoDB客户端，用于执行实际的数据库操作
  private final TableMetadataManager metadataManager; // 表元数据管理器，用于获取表的元数据信息
  private final String namespacePrefix; // 命名空间前缀，用于支持多租户场景下的表名前缀

  /**
   * Constructs a {@code BatchHandler} with the specified {@link DynamoDbClient} and {@link
   * TableMetadataManager} // 构造函数，初始化批量操作处理器
   *
   * @param client {@code DynamoDbClient} to create a statement with // DynamoDB客户端实例
   * @param metadataManager {@code TableMetadataManager} // 表元数据管理器实例
   * @param namespacePrefix a namespace prefix // 命名空间前缀字符串
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露内部引用
  public BatchHandler( // 构造函数，创建批量操作处理器实例
      DynamoDbClient client, // DynamoDB客户端参数
      TableMetadataManager metadataManager, // 表元数据管理器参数
      Optional<String> namespacePrefix) { // 命名空间前缀参数，使用Optional包装
    this.client = client; // 保存DynamoDB客户端引用
    this.metadataManager = metadataManager; // 保存表元数据管理器引用
    this.namespacePrefix = namespacePrefix.orElse(""); // 设置命名空间前缀，如果不存在则为空字符串
  }

  /**
   * Executes the specified list of {@link Mutation}s in batch. All the {@link Mutation}s in the
   * list must be for the same partition. // 批量执行指定的变异操作列表，所有操作必须属于同一个分区
   *
   * @param mutations a list of {@code Mutation}s to execute // 要执行的变异操作列表
   * @throws NoMutationException if at least one of conditional {@code Mutation}s fails because it
   *     didn't meet the condition // 如果至少一个条件变异操作因条件不满足而失败，抛出此异常
   */
  public void handle(List<? extends Mutation> mutations) throws ExecutionException { // 批量处理变异操作的主方法
    if (mutations.size() > 100) { // 检查批量操作数量是否超过DynamoDB限制
      throw new IllegalArgumentException(CoreError.DYNAMO_BATCH_SIZE_EXCEEDED.buildMessage()); // 抛出批量大小超限异常
    }

    TableMetadata tableMetadata = metadataManager.getTableMetadata(mutations.get(0)); // 获取第一个操作的表元数据，假设所有操作属于同一表
    mutations = copyAndAppendNamespacePrefix(mutations); // 复制变异操作列表并追加命名空间前缀

    TransactWriteItemsRequest.Builder builder = TransactWriteItemsRequest.builder(); // 创建事务写入请求构建器
    List<TransactWriteItem> transactItems = new ArrayList<>(); // 创建事务写入项列表
    mutations.forEach(m -> transactItems.add(makeWriteItem(m, tableMetadata))); // 遍历所有变异操作，转换为事务写入项
    builder.transactItems(transactItems); // 将事务写入项列表设置到请求构建器

    try { // 开始执行事务写入
      client.transactWriteItems(builder.build()); // 调用DynamoDB客户端执行事务写入操作
    } catch (TransactionCanceledException e) { // 捕获事务取消异常
      boolean allReasonsAreTransactionConflicts = true; // 初始化标志，假设所有取消原因都是事务冲突
      for (CancellationReason reason : e.cancellationReasons()) { // 遍历所有取消原因
        if (reason.code().equals("ConditionalCheckFailed")) { // 如果是条件检查失败
          throw new NoMutationException(CoreError.NO_MUTATION_APPLIED.buildMessage(), mutations, e); // 抛出无变异应用异常
        }
        if (!reason.code().equals("TransactionConflict") && !reason.code().equals("None")) { // 如果原因不是事务冲突也不是None
          allReasonsAreTransactionConflicts = false; // 设置标志为false，表示存在其他类型的错误
        }
      }
      if (allReasonsAreTransactionConflicts) { // 如果所有取消原因都是事务冲突
        // If all the reasons of the cancellation are "TransactionConflict", throw
        // RetriableExecutionException // 如果所有取消原因都是事务冲突，抛出可重试异常
        throw new RetriableExecutionException( // 抛出可重试执行异常
            CoreError.DYNAMO_TRANSACTION_CONFLICT_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), // 构建错误消息
            e); // 传递原始异常
      }

      throw new ExecutionException( // 抛出执行异常
          CoreError.DYNAMO_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建错误消息并传递原始异常
    } catch (DynamoDbException e) { // 捕获DynamoDB异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.DYNAMO_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建错误消息并传递原始异常
    }
  }

  private TransactWriteItem makeWriteItem(Mutation mutation, TableMetadata tableMetadata) { // 创建事务写入项
    TransactWriteItem.Builder itemBuilder = TransactWriteItem.builder(); // 创建事务写入项构建器

    if (mutation instanceof com.scalar.db.api.Put) { // 如果变异操作是Put操作
      itemBuilder.update(makeUpdate((com.scalar.db.api.Put) mutation, tableMetadata)); // 构建Update操作并设置到构建器
    } else { // 否则是Delete操作
      itemBuilder.delete(makeDelete((com.scalar.db.api.Delete) mutation, tableMetadata)); // 构建Delete操作并设置到构建器
    }

    return itemBuilder.build(); // 构建并返回事务写入项
  }

  private Update makeUpdate(com.scalar.db.api.Put put, TableMetadata tableMetadata) { // 构建Update操作
    DynamoMutation dynamoMutation = new DynamoMutation(put, tableMetadata); // 创建DynamoDB变异操作包装器
    Update.Builder updateBuilder = Update.builder(); // 创建Update操作构建器
    String expression; // 声明更新表达式字符串
    String condition = null; // 声明条件表达式，默认为null
    Map<String, String> expressionAttributeNameMap; // 声明表达式属性名称映射
    Map<String, AttributeValue> bindMap; // 声明绑定值映射

    if (!put.getCondition().isPresent()) { // 如果Put操作没有条件
      expression = dynamoMutation.getUpdateExpressionWithKey(); // 获取包含主键的更新表达式
      expressionAttributeNameMap = dynamoMutation.getColumnMapWithKey(); // 获取包含主键的列名映射
      bindMap = dynamoMutation.getValueBindMapWithKey(); // 获取包含主键的值绑定映射
    } else if (put.getCondition().get() instanceof PutIfNotExists) { // 如果条件是PutIfNotExists（仅当不存在时插入）
      expression = dynamoMutation.getUpdateExpressionWithKey(); // 获取包含主键的更新表达式
      expressionAttributeNameMap = dynamoMutation.getColumnMapWithKey(); // 获取包含主键的列名映射
      bindMap = dynamoMutation.getValueBindMapWithKey(); // 获取包含主键的值绑定映射
      condition = dynamoMutation.getIfNotExistsCondition(); // 获取不存在条件表达式
    } else if (put.getCondition().get() instanceof PutIfExists) { // 如果条件是PutIfExists（仅当存在时更新）
      expression = dynamoMutation.getUpdateExpression(); // 获取更新表达式
      condition = dynamoMutation.getIfExistsCondition(); // 获取存在条件表达式
      expressionAttributeNameMap = dynamoMutation.getColumnMap(); // 获取列名映射
      bindMap = dynamoMutation.getValueBindMap(); // 获取值绑定映射
    } else { // 否则是PutIf条件
      assert put.getCondition().get() instanceof PutIf; // 断言条件是PutIf
      expression = dynamoMutation.getUpdateExpression(); // 获取更新表达式
      condition = dynamoMutation.getIfExistsCondition() + " AND " + dynamoMutation.getCondition(); // 组合存在条件和自定义条件
      expressionAttributeNameMap = dynamoMutation.getColumnMap(); // 获取列名映射
      expressionAttributeNameMap.putAll(dynamoMutation.getConditionColumnMap()); // 合并条件列名映射
      bindMap = dynamoMutation.getConditionBindMap(); // 获取条件值绑定映射
      bindMap.putAll(dynamoMutation.getValueBindMap()); // 合并值绑定映射
    }

    return updateBuilder // 返回构建的Update操作
        .tableName(dynamoMutation.getTableName()) // 设置表名
        .key(dynamoMutation.getKeyMap()) // 设置主键映射
        .updateExpression(expression) // 设置更新表达式
        .conditionExpression(condition) // 设置条件表达式
        .expressionAttributeValues(bindMap) // 设置表达式属性值
        .expressionAttributeNames(expressionAttributeNameMap) // 设置表达式属性名称
        .build(); // 构建Update操作
  }

  private Delete makeDelete(com.scalar.db.api.Delete delete, TableMetadata tableMetadata) { // 构建Delete操作
    DynamoMutation dynamoMutation = new DynamoMutation(delete, tableMetadata); // 创建DynamoDB变异操作包装器
    Delete.Builder deleteBuilder = // 创建Delete操作构建器并设置表名和主键
        Delete.builder().tableName(dynamoMutation.getTableName()).key(dynamoMutation.getKeyMap());

    if (delete.getCondition().isPresent()) { // 如果Delete操作有条件
      String condition; // 声明条件表达式字符串

      if (delete.getCondition().get() instanceof DeleteIfExists) { // 如果条件是DeleteIfExists（仅当存在时删除）
        condition = dynamoMutation.getIfExistsCondition(); // 获取存在条件表达式
      } else { // 否则是DeleteIf条件
        assert delete.getCondition().get() instanceof DeleteIf; // 断言条件是DeleteIf
        condition = dynamoMutation.getIfExistsCondition() + " AND " + dynamoMutation.getCondition(); // 组合存在条件和自定义条件
        deleteBuilder.expressionAttributeNames(dynamoMutation.getConditionColumnMap()); // 设置表达式属性名称
        Map<String, AttributeValue> bindMap = dynamoMutation.getConditionBindMap(); // 获取条件值绑定映射
        deleteBuilder.expressionAttributeValues(bindMap); // 设置表达式属性值
      }

      deleteBuilder.conditionExpression(condition); // 设置条件表达式
    }

    return deleteBuilder.build(); // 构建并返回Delete操作
  }

  private List<? extends Mutation> copyAndAppendNamespacePrefix( // 复制变异操作列表并追加命名空间前缀
      List<? extends Mutation> mutations) { // 变异操作列表参数
    return mutations.stream() // 将列表转换为流
        .map( // 映射每个变异操作
            m -> { // 对每个变异操作进行处理
              if (m instanceof Put) { // 如果是Put操作
                return copyAndAppendNamespacePrefix((Put) m); // 调用Put操作的复制方法
              } else { // 否则是Delete操作
                assert m instanceof com.scalar.db.api.Delete; // 断言是Delete操作
                return copyAndAppendNamespacePrefix((com.scalar.db.api.Delete) m); // 调用Delete操作的复制方法
              }
            })
        .collect(Collectors.toList()); // 收集结果为列表
  }

  private Put copyAndAppendNamespacePrefix(Put put) { // 复制Put操作并追加命名空间前缀
    assert put.forNamespace().isPresent(); // 断言Put操作有命名空间
    return Put.newBuilder(put).namespace(namespacePrefix + put.forNamespace().get()).build(); // 创建新的Put操作，追加命名空间前缀
  }

  private com.scalar.db.api.Delete copyAndAppendNamespacePrefix(com.scalar.db.api.Delete delete) { // 复制Delete操作并追加命名空间前缀
    assert delete.forNamespace().isPresent(); // 断言Delete操作有命名空间
    return com.scalar.db.api.Delete.newBuilder(delete) // 创建新的Delete操作构建器
        .namespace(namespacePrefix + delete.forNamespace().get()) // 追加命名空间前缀
        .build(); // 构建Delete操作
  }
}