package com.scalar.db.storage.dynamo;

import static com.google.common.base.Preconditions.checkNotNull;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import javax.annotation.concurrent.ThreadSafe;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.TransactionConflictException;

/**
 * A handler class for delete statements // 处理删除语句的处理器类，负责将ScalarDB的Delete操作转换为DynamoDB的DeleteItem请求
 *
 * @author Yuji Ito
 */
@ThreadSafe
public class DeleteStatementHandler { // 删除语句处理器，线程安全类，用于处理ScalarDB中的删除操作并转换为DynamoDB的删除请求
  private final DynamoDbClient client; // DynamoDB客户端，用于执行实际的删除操作
  private final TableMetadataManager metadataManager; // 表元数据管理器，用于获取表的元数据信息（如分区键、聚类键等）
  private final String namespacePrefix; // 命名空间前缀，用于在多租户环境中隔离不同命名空间的数据

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public DeleteStatementHandler( // 构造函数，初始化删除语句处理器，接收DynamoDB客户端、元数据管理器和可选的命名空间前缀
      DynamoDbClient client, // DynamoDB客户端参数
      TableMetadataManager metadataManager, // 表元数据管理器参数
      Optional<String> namespacePrefix) { // 可选的命名空间前缀参数
    this.client = checkNotNull(client); // 校验客户端不为空并赋值
    this.metadataManager = checkNotNull(metadataManager); // 校验元数据管理器不为空并赋值
    this.namespacePrefix = namespacePrefix.orElse(""); // 设置命名空间前缀，如果不存在则使用空字符串
  }

  public void handle(Delete delete) throws ExecutionException { // 处理删除操作的主入口方法，接收Delete操作对象并执行删除，可能抛出执行异常
    TableMetadata tableMetadata = metadataManager.getTableMetadata(delete); // 从元数据管理器获取目标表的元数据信息
    delete = copyAndAppendNamespacePrefix(delete); // 复制Delete对象并在命名空间前加上配置的前缀

    try { // 开始尝试执行删除操作
      delete(delete, tableMetadata); // 调用私有delete方法执行实际的删除操作
    } catch (ConditionalCheckFailedException e) { // 捕获DynamoDB的条件检查失败异常（表示条件不满足）
      throw new NoMutationException( // 抛出无变更异常，表示由于条件不满足导致删除操作未执行
          CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(delete), e); // 构建异常消息，包含核心错误信息和原始Delete对象
    } catch (TransactionConflictException e) { // 捕获DynamoDB的事务冲突异常
      throw new RetriableExecutionException( // 抛出可重试执行异常，表示遇到事务冲突可以重试
          CoreError.DYNAMO_TRANSACTION_CONFLICT_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), // 构建事务冲突错误消息
          e); // 传递原始异常
    } catch (DynamoDbException e) { // 捕获DynamoDB的通用异常
      throw new ExecutionException( // 抛出执行异常，表示DynamoDB操作失败
          CoreError.DYNAMO_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建DynamoDB错误消息并传递原始异常
    }
  }

  private void delete(Delete delete, TableMetadata tableMetadata) { // 私有方法，执行实际的删除操作，接收Delete对象和表元数据
    DynamoMutation dynamoMutation = new DynamoMutation(delete, tableMetadata); // 创建DynamoMutation对象，将ScalarDB的Delete操作转换为DynamoDB格式

    DeleteItemRequest.Builder builder = // 创建DeleteItemRequest构建器，用于构建DynamoDB的删除请求
        DeleteItemRequest.builder() // 获取DeleteItemRequest的构建器实例
            .tableName(dynamoMutation.getTableName()) // 设置要删除的表名
            .key(dynamoMutation.getKeyMap()); // 设置要删除的项的主键（分区键和聚类键）

    if (delete.getCondition().isPresent()) { // 检查Delete操作是否包含条件（如DeleteIf或DeleteIfExists）
      String condition; // 声明条件表达式字符串变量

      if (delete.getCondition().get() instanceof DeleteIfExists) { // 判断条件类型是否为DeleteIfExists（仅当记录存在时删除）
        condition = dynamoMutation.getIfExistsCondition(); // 获取"仅当记录存在时"的条件表达式
      } else { // 否则条件类型为DeleteIf（自定义条件删除）
        assert delete.getCondition().get() instanceof DeleteIf; // 断言条件类型为DeleteIf
        condition = dynamoMutation.getIfExistsCondition() + " AND " + dynamoMutation.getCondition(); // 组合条件：记录存在 AND 自定义条件
        builder.expressionAttributeNames(dynamoMutation.getConditionColumnMap()); // 设置条件表达式中使用的属性名称占位符映射
        Map<String, AttributeValue> bindMap = dynamoMutation.getConditionBindMap(); // 获取条件表达式中使用的属性值绑定映射
        builder.expressionAttributeValues(bindMap); // 设置条件表达式中使用的属性值
      }

      builder.conditionExpression(condition); // 将条件表达式设置到DeleteItemRequest中
    }

    client.deleteItem(builder.build()); // 调用DynamoDB客户端执行删除操作
  }

  private Delete copyAndAppendNamespacePrefix(Delete delete) { // 私有方法，复制Delete对象并在命名空间前添加配置的前缀
    assert delete.forNamespace().isPresent(); // 断言Delete对象包含命名空间信息
    return Delete.newBuilder(delete) // 使用Delete构建器复制原始Delete对象
        .namespace(namespacePrefix + delete.forNamespace().get()) // 设置新的命名空间，前缀加上原始命名空间
        .build(); // 构建并返回新的Delete对象
  }
}
