package com.scalar.db.storage.cosmos; // Cosmos数据库存储实现包，包含Azure Cosmos DB的适配器实现

import com.azure.cosmos.CosmosClient; // Azure Cosmos DB客户端，用于与Cosmos数据库交互
import com.azure.cosmos.CosmosException; // Cosmos DB异常类，封装数据库操作错误
import com.scalar.db.api.Mutation; // Mutation接口，表示对数据的修改操作（插入、更新、删除等）
import com.scalar.db.api.TableMetadata; // 表元数据接口，包含表的分区键、列定义等信息
import com.scalar.db.common.CoreError; // 核心错误枚举，定义了ScalarDB框架中的标准错误码和错误消息
import com.scalar.db.common.TableMetadataManager; // 表元数据管理器，负责缓存和获取表的元数据信息
import com.scalar.db.exception.storage.ExecutionException; // 执行异常，表示存储操作过程中的错误
import com.scalar.db.exception.storage.NoMutationException; // 无修改异常，表示条件变更因条件未满足而失败
import com.scalar.db.exception.storage.RetriableExecutionException; // 可重试执行异常，表示可以重试的临时性错误
import java.util.ArrayList; // 动态数组列表，用于存储可变长度的元素集合
import java.util.List; // 列表接口，定义了有序集合的通用行为
import javax.annotation.concurrent.ThreadSafe; // 线程安全注解，标识该类可以在多线程环境下安全使用

/**
 * A handler for a batch // 批处理器，负责处理批量变更操作，通过Cosmos DB的存储过程实现原子性批处理
 *
 * @author Yuji Ito // 作者信息
 */
@ThreadSafe // 标注为线程安全类，确保多线程环境下共享实例的安全性
public class BatchHandler { // 批处理器类，封装了Cosmos DB批量变更的核心逻辑
  private static final String MUTATION_STORED_PROCEDURE = "mutate.js"; // 存储过程文件名，Cosmos DB中执行批量变更的JavaScript存储过程
  private final CosmosClient client; // Cosmos客户端实例，用于与Azure Cosmos DB服务建立连接和执行操作
  private final TableMetadataManager metadataManager; // 表元数据管理器，用于获取表的元数据信息（分区键、列类型等）

  /**
   * Constructs a {@code BatchHandler} with the specified {@link CosmosClient} and {@link
   * TableMetadataManager} // 构造函数，创建批处理器实例并初始化必要的依赖组件
   *
   * @param client {@code CosmosClient} to create a statement with // Cosmos客户端参数，用于与数据库交互
   * @param metadataManager {@code TableMetadataManager} // 表元数据管理器参数，用于获取表结构信息
   */
  public BatchHandler(CosmosClient client, TableMetadataManager metadataManager) { // 构造函数，初始化批处理器的客户端和元数据管理器
    this.client = client; // 保存Cosmos客户端引用到实例变量
    this.metadataManager = metadataManager; // 保存表元数据管理器引用到实例变量
  }

  /**
   * Execute the specified list of {@link Mutation}s in batch. All the {@link Mutation}s in the list
   * must be for the same partition. // 批量执行变更操作列表，要求所有变更必须属于同一个分区以保证原子性
   *
   * @param mutations a list of {@code Mutation}s to execute // 变更操作列表参数，包含要执行的插入、更新或删除操作
   * @throws NoMutationException if at least one of conditional {@code Mutation}s fails because it
   *     didn't meet the condition // 当条件变更因条件未满足而失败时抛出此异常
   */
  public void handle(List<? extends Mutation> mutations) throws ExecutionException { // 批处理主方法，执行变更操作列表
    TableMetadata tableMetadata = metadataManager.getTableMetadata(mutations.get(0)); // 从第一个变更操作获取表名，然后查询对应的表元数据
    try { // 开始异常捕获块，处理存储过程执行过程中可能出现的错误
      executeStoredProcedure(mutations, tableMetadata); // 调用存储过程执行批量变更操作
    } catch (CosmosException e) { // 捕获Cosmos DB特定的异常
      throwException(e, mutations); // 根据异常类型转换为ScalarDB标准异常并抛出
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常，包含错误消息和原始异常
          CoreError.COSMOS_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建错误消息，使用核心错误码COSMOS_ERROR_OCCURRED_IN_MUTATION
    }
  }

  private void executeStoredProcedure( // 私有方法，执行Cosmos DB存储过程来完成批量变更
      List<? extends Mutation> mutations, TableMetadata tableMetadata) throws CosmosException { // 参数：变更操作列表和表元数据，可能抛出Cosmos异常
    List<Integer> types = new ArrayList<>(); // 创建列表存储变更类型枚举的序数值，用于传递给存储过程
    List<Record> records = new ArrayList<>(); // 创建列表存储变更记录对象，包含实际的键值数据
    List<String> queries = new ArrayList<>(); // 创建列表存储条件查询语句，用于条件变更的预检查

    mutations.forEach( // 遍历所有变更操作，将其转换为存储过程所需的参数格式
        mutation -> { // 对每个变更操作进行处理
          CosmosMutation cosmosMutation = new CosmosMutation(mutation, tableMetadata); // 创建Cosmos变更对象，封装ScalarDB变更操作和表元数据
          types.add(cosmosMutation.getMutationType().ordinal()); // 获取变更类型枚举的序数值并添加到类型列表
          records.add(cosmosMutation.makeRecord()); // 生成记录对象（包含分区键、排序键和列值）并添加到记录列表
          queries.add(cosmosMutation.makeConditionalQuery()); // 生成条件查询语句（用于条件变更）并添加到查询列表
        }); // 结束forEach循环
    List<Object> args = new ArrayList<>(); // 创建存储过程参数列表
    args.add(mutations.size()); // 第一个参数：变更操作的数量
    args.addAll(types); // 添加所有变更类型
    args.addAll(records); // 添加所有变更记录
    args.addAll(queries); // 添加所有条件查询

    CosmosMutation cosmosMutation = new CosmosMutation(mutations.get(0), tableMetadata); // 使用第一个变更操作创建Cosmos变更对象，用于获取容器和分区键信息
    client // 获取Cosmos客户端
        .getDatabase(mutations.get(0).forNamespace().get()) // 获取数据库对象（命名空间）
        .getContainer(mutations.get(0).forTable().get()) // 获取容器对象（表）
        .getScripts() // 获取脚本管理器
        .getStoredProcedure(MUTATION_STORED_PROCEDURE) // 获取mutate.js存储过程
        .execute(args, cosmosMutation.getStoredProcedureOptions()); // 执行存储过程，传入参数和选项（如分区键）
  }

  private void throwException(CosmosException exception, List<? extends Mutation> mutations) // 私有方法，将Cosmos异常转换为ScalarDB标准异常
      throws ExecutionException { // 可能抛出执行异常
    int statusCode = exception.getSubStatusCode(); // 获取Cosmos异常的子状态码，用于判断具体的错误类型

    if (statusCode == CosmosErrorCode.PRECONDITION_FAILED.get()) { // 判断是否为条件失败错误（412），表示条件变更的条件未满足
      throw new NoMutationException( // 抛出无修改异常
          CoreError.NO_MUTATION_APPLIED.buildMessage(), mutations, exception); // 使用核心错误码NO_MUTATION_APPLIED构建错误消息，并传递变更列表和原始异常
    } else if (statusCode == CosmosErrorCode.RETRY_WITH.get()) { // 判断是否为429错误（Too Many Requests），表示需要重试
      throw new RetriableExecutionException( // 抛出可重试执行异常
          CoreError.COSMOS_RETRY_WITH_ERROR_OCCURRED_IN_MUTATION.buildMessage( // 使用核心错误码COSMOS_RETRY_WITH_ERROR_OCCURRED_IN_MUTATION
              exception.getMessage()), // 传入异常消息
          exception); // 传递原始异常
    }

    throw new ExecutionException( // 其他情况抛出通用执行异常
        CoreError.COSMOS_ERROR_OCCURRED_IN_MUTATION.buildMessage(exception.getMessage()), // 使用核心错误码COSMOS_ERROR_OCCURRED_IN_MUTATION构建错误消息
        exception); // 传递原始异常
  }
}