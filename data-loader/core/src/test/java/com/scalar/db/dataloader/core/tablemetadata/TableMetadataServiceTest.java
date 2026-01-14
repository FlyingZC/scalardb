package com.scalar.db.dataloader.core.tablemetadata;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.UnitTestUtils;
import com.scalar.db.exception.storage.ExecutionException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class TableMetadataServiceTest { // TableMetadataService的单元测试类，用于验证表元数据服务的功能是否正确

  DistributedTransactionAdmin transactionAdmin; // 模拟的分布式事务管理器，用于测试TableMetadataService的行为
  TableMetadataService tableMetadataService; // 被测试的表元数据服务实例，负责获取和管理表元数据

  @BeforeEach
  void setup() throws ExecutionException { // 每个测试方法执行前的初始化方法，创建模拟对象和被测试的服务实例
    transactionAdmin = Mockito.mock(DistributedTransactionAdmin.class); // 使用Mockito创建DistributedTransactionAdmin的模拟对象
    Mockito.when(transactionAdmin.getTableMetadata("namespace", "table")) // 当调用getTableMetadata方法并传入"namespace"和"table"参数时
        .thenReturn(UnitTestUtils.createTestTableMetadata()); // 返回测试用的表元数据对象
    tableMetadataService = new TableMetadataService(transactionAdmin); // 使用模拟的事务管理器创建TableMetadataService实例
  }

  @Test
  void getTableMetadata_withValidNamespaceAndTable_shouldReturnTableMetadataMap() // 测试方法：验证当传入有效的命名空间和表名时，能够正确返回表元数据映射
      throws TableMetadataException { // 可能抛出表元数据异常

    Map<String, TableMetadata> expected = new HashMap<>(); // 创建预期的映射对象，用于存储期望的表元数据结果
    expected.put("namespace.table", UnitTestUtils.createTestTableMetadata()); // 将测试用的表元数据放入预期映射中，键为"namespace.table"
    TableMetadataRequest tableMetadataRequest = new TableMetadataRequest("namespace", "table"); // 创建表元数据请求对象，指定命名空间为"namespace"，表名为"table"
    Map<String, TableMetadata> output = // 调用tableMetadataService的getTableMetadata方法，传入包含单个请求的集合
        tableMetadataService.getTableMetadata(Collections.singleton(tableMetadataRequest)); // 获取实际的表元数据映射结果
    Assertions.assertEquals(expected.get("namespace.table"), output.get("namespace.table")); // 断言预期结果和实际结果中的表元数据是否相等
  }

  @Test
  void getTableMetadata_withInvalidNamespaceAndTable_shouldThrowException() { // 测试方法：验证当传入无效的命名空间和表名时，能够正确抛出异常
    TableMetadataRequest tableMetadataRequest = new TableMetadataRequest("namespace2", "table2"); // 创建表元数据请求对象，指定不存在的命名空间"namespace2"和表名"table2"
    assertThatThrownBy( // 使用AssertJ的断言方法验证是否会抛出异常
            () -> // 执行lambda表达式中的代码
                tableMetadataService.getTableMetadata(Collections.singleton(tableMetadataRequest))) // 调用getTableMetadata方法，传入包含无效请求的集合
        .isInstanceOf(TableMetadataException.class) // 验证抛出的异常类型是否为TableMetadataException
        .hasMessage( // 验证异常消息是否包含指定的错误信息
            DataLoaderError.MISSING_NAMESPACE_OR_TABLE.buildMessage("namespace2", "table2")); // 构建缺失命名空间或表的错误消息，包含"namespace2"和"table2"
  }
}