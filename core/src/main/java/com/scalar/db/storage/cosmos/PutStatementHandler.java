package com.scalar.db.storage.cosmos; // 包声明，定义PutStatementHandler属于com.scalar.db.storage.cosmos包

import com.azure.cosmos.CosmosClient; // 导入Cosmos客户端类，用于与Azure Cosmos DB服务进行交互
import com.azure.cosmos.CosmosException; // 导入Cosmos异常类，用于处理Cosmos DB操作过程中抛出的异常
import com.scalar.db.api.Mutation; // 导入Mutation接口，表示对数据库的变更操作（插入、更新、删除）
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的结构信息如列名、列类型、分区键等
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器，用于获取和管理表的元数据
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类，用于表示存储操作执行过程中发生的错误
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，标记类为线程安全的，可以在多线程环境下安全使用

/**
 * A handler class for put statements // 这是一个处理Put操作的处理器类，专门用于执行Put（插入或更新）语句
 *
 * @author Yuji Ito // 作者信息
 */
@ThreadSafe // 标记此类为线程安全的，确保多线程环境下访问不会出现数据竞争问题
public class PutStatementHandler extends MutateStatementHandler { // Put语句处理器类，继承自MutateStatementHandler，专门处理Cosmos DB中的Put操作

  public PutStatementHandler(CosmosClient client, TableMetadataManager metadataManager) { // 构造函数，初始化PutStatementHandler实例，接收Cosmos客户端和表元数据管理器作为参数
    super(client, metadataManager); // 调用父类MutateStatementHandler的构造函数，将Cosmos客户端和表元数据管理器传递给父类进行初始化
  } // 构造函数结束

  @Override // 重写父类MutateStatementHandler的execute方法，实现Put操作的具体执行逻辑
  protected void execute(Mutation mutation) throws CosmosException, ExecutionException { // 执行Put操作的方法，接收Mutation对象作为参数，可能抛出Cosmos异常或执行异常
    TableMetadata tableMetadata = metadataManager.getTableMetadata(mutation); // 从表元数据管理器中获取mutation操作对应的表元数据，包含表的结构信息
    executeStoredProcedure(mutation, tableMetadata); // 调用父类方法执行存储过程，将mutation和表元数据传递给存储过程进行实际的插入或更新操作
  } // execute方法结束
} // PutStatementHandler类结束
