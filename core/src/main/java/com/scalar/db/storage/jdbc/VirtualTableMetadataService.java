package com.scalar.db.storage.jdbc;

import static com.scalar.db.storage.jdbc.JdbcAdmin.execute;
import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.io.DataType;
import edu.umd.cs.findbugs.annotations.Nullable;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@SuppressFBWarnings("OBL_UNSATISFIED_OBLIGATION")
public class VirtualTableMetadataService { // 虚拟表元数据服务类，负责管理JDBC存储中虚拟表的元数据信息，包括虚拟表的创建、查询、删除等操作，支持虚拟表与源表的关联关系管理
  private static final String TABLE_NAME = "virtual_tables"; // 存储虚拟表元数据的内部表名常量
  private static final String COL_FULL_TABLE_NAME = "full_table_name"; // 虚拟表完整表名字段常量，格式为namespace.table
  private static final String COL_LEFT_SOURCE_TABLE_FULL_TABLE_NAME = // 左源表完整表名字段常量，用于存储虚拟表左侧关联的源表
      "left_source_table_full_table_name";
  private static final String COL_RIGHT_SOURCE_TABLE_FULL_TABLE_NAME = // 右源表完整表名字段常量，用于存储虚拟表右侧关联的源表
      "right_source_table_full_table_name";
  private static final String COL_JOIN_TYPE = "join_type"; // 连接类型字段常量，存储虚拟表的连接方式（如INNER、LEFT等）
  private static final String COL_ATTRIBUTES = "attributes"; // 属性字段常量，存储虚拟表的额外属性信息（JSON格式）

  private final String metadataSchema; // 元数据schema名称，用于标识存储虚拟表元数据的数据库schema
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略接口，用于处理不同数据库的SQL方言差异

  VirtualTableMetadataService(String metadataSchema, RdbEngineStrategy rdbEngine) { // 构造函数，初始化虚拟表元数据服务
    this.metadataSchema = metadataSchema; // 设置元数据schema名称
    this.rdbEngine = rdbEngine; // 设置数据库引擎策略实例
  }

  void createVirtualTablesTableIfNotExists(Connection connection) throws SQLException { // 如果不存在则创建虚拟表元数据存储表，用于持久化虚拟表的配置信息
    String createTableStatement = // 构建创建虚拟表元数据表的SQL语句
        "CREATE TABLE " // SQL创建表关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 拼接完整的元数据表名（包含schema和表名，并根据数据库引擎进行标识符包装）
            + "(" // 开始定义表字段
            + enclose(COL_FULL_TABLE_NAME) // 包装虚拟表完整表名字段名
            + " " // 字段名与类型之间的空格
            + getTextType(128, true) // 获取文本类型（长度128，作为主键），根据数据库引擎返回相应的数据类型
            + ", " // 字段分隔符
            + enclose(COL_LEFT_SOURCE_TABLE_FULL_TABLE_NAME) // 包装左源表完整表名字段名
            + " " // 字段名与类型之间的空格
            + getTextType(128, true) // 获取文本类型（长度128，作为键），根据数据库引擎返回相应的数据类型
            + ", " // 字段分隔符
            + enclose(COL_RIGHT_SOURCE_TABLE_FULL_TABLE_NAME) // 包装右源表完整表名字段名
            + " " // 字段名与类型之间的空格
            + getTextType(128, true) // 获取文本类型（长度128，作为键），根据数据库引擎返回相应的数据类型
            + ", " // 字段分隔符
            + enclose(COL_JOIN_TYPE) // 包装连接类型字段名
            + " " // 字段名与类型之间的空格
            + getTextType(20, false) // 获取文本类型（长度20，非键），用于存储连接类型枚举值
            + ", " // 字段分隔符
            + enclose(COL_ATTRIBUTES) // 包装属性字段名
            + " " // 字段名与类型之间的空格
            + rdbEngine.getDataTypeForEngine(DataType.TEXT) // 获取数据库引擎对应的TEXT类型，用于存储JSON格式的属性
            + ", " // 字段分隔符
            + "PRIMARY KEY (" // 定义主键约束开始
            + enclose(COL_FULL_TABLE_NAME) // 指定虚拟表完整表名作为主键
            + "))"; // 结束主键定义和表定义
    createTable(connection, createTableStatement, true); // 调用创建表方法，传入连接、SQL语句和true表示使用IF NOT EXISTS语法
  }

  void deleteVirtualTablesTableIfEmpty(Connection connection) throws SQLException { // 如果虚拟表元数据表为空则删除该表，用于清理不再需要的元数据表
    if (isVirtualTablesTableEmpty(connection)) { // 检查虚拟表元数据表是否为空
      deleteTable(connection, encloseFullTableName(metadataSchema, TABLE_NAME)); // 如果为空则删除该表
    }
  }

  private boolean isVirtualTablesTableEmpty(Connection connection) throws SQLException { // 检查虚拟表元数据表是否为空，通过查询表中是否有任何记录来判断
    String selectAllTables = "SELECT * FROM " + encloseFullTableName(metadataSchema, TABLE_NAME); // 构建查询所有记录的SQL语句
    try (Statement statement = connection.createStatement(); // 创建Statement对象用于执行SQL
        ResultSet results = statement.executeQuery(selectAllTables)) { // 执行查询并获取结果集
      return !results.next(); // 如果结果集没有下一条记录，说明表为空，返回true
    }
  }

  void insertIntoVirtualTablesTable( // 向虚拟表元数据表中插入一条新记录，用于注册一个新创建的虚拟表
      Connection connection, // 数据库连接对象
      String namespace, // 虚拟表所在的命名空间
      String table, // 虚拟表名称
      String leftSourceNamespace, // 左源表所在的命名空间
      String leftSourceTable, // 左源表名称
      String rightSourceNamespace, // 右源表所在的命名空间
      String rightSourceTable, // 右源表名称
      VirtualTableJoinType joinType, // 连接类型（INNER、LEFT、RIGHT等）
      String attributes) // 虚拟表的属性信息（JSON格式）
      throws SQLException {
    String insertStatement = // 构建插入语句，使用参数化查询防止SQL注入
        "INSERT INTO " + encloseFullTableName(metadataSchema, TABLE_NAME) + " VALUES (?,?,?,?,?)"; // 插入5个占位符对应的值
    try (PreparedStatement preparedStatement = connection.prepareStatement(insertStatement)) { // 创建预处理语句对象
      preparedStatement.setString(1, getFullTableName(namespace, table)); // 设置第1个参数：虚拟表的完整表名
      preparedStatement.setString(2, getFullTableName(leftSourceNamespace, leftSourceTable)); // 设置第2个参数：左源表的完整表名
      preparedStatement.setString(3, getFullTableName(rightSourceNamespace, rightSourceTable)); // 设置第3个参数：右源表的完整表名
      preparedStatement.setString(4, joinType.name()); // 设置第4个参数：连接类型的枚举名称
      preparedStatement.setString(5, attributes); // 设置第5个参数：属性JSON字符串
      preparedStatement.execute(); // 执行插入操作
    }
  }

  void deleteFromVirtualTablesTable(Connection connection, String namespace, String table) // 从虚拟表元数据表中删除指定虚拟表的记录，用于注销虚拟表
      throws SQLException {
    String deleteStatement = // 构建删除语句
        "DELETE FROM " // SQL删除关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 指定要删除记录的表
            + " WHERE " // WHERE条件开始
            + enclose(COL_FULL_TABLE_NAME) // 指定条件字段为虚拟表完整表名
            + " = ?"; // 使用参数占位符
    try (PreparedStatement preparedStatement = connection.prepareStatement(deleteStatement)) { // 创建预处理语句对象
      preparedStatement.setString(1, getFullTableName(namespace, table)); // 设置参数：要删除的虚拟表的完整表名
      preparedStatement.execute(); // 执行删除操作
    }
  }

  @Nullable
  VirtualTableInfo getVirtualTableInfo(Connection connection, String namespace, String table) // 获取指定虚拟表的元数据信息，返回VirtualTableInfo对象或null
      throws SQLException {
    if (!internalTableExists(connection, metadataSchema, TABLE_NAME)) { // 检查虚拟表元数据表是否存在
      return null; // 如果表不存在，返回null
    }

    String selectStatement = // 构建查询语句
        "SELECT * FROM " // 查询所有字段
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 指定查询的表
            + " WHERE " // WHERE条件开始
            + enclose(COL_FULL_TABLE_NAME) // 指定条件字段为虚拟表完整表名
            + " = ?"; // 使用参数占位符
    try (PreparedStatement preparedStatement = connection.prepareStatement(selectStatement)) { // 创建预处理语句对象
      preparedStatement.setString(1, getFullTableName(namespace, table)); // 设置参数：要查询的虚拟表的完整表名
      try (ResultSet results = preparedStatement.executeQuery()) { // 执行查询并获取结果集
        if (results.next()) { // 如果结果集中有记录
          return createVirtualTableInfoFromResultSet(results); // 从结果集创建VirtualTableInfo对象并返回
        }

        return null; // 如果结果集为空，返回null
      }
    }
  }

  List<VirtualTableInfo> getVirtualTableInfosBySourceTable( // 根据源表查询所有引用该源表的虚拟表列表，用于删除源表前检查依赖关系
      Connection connection, String sourceNamespace, String sourceTable) throws SQLException {
    if (!internalTableExists(connection, metadataSchema, TABLE_NAME)) { // 检查虚拟表元数据表是否存在
      return new ArrayList<>(); // 如果表不存在，返回空列表
    }

    String selectStatement = // 构建查询语句
        "SELECT * FROM " // 查询所有字段
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 指定查询的表
            + " WHERE " // WHERE条件开始
            + enclose(COL_LEFT_SOURCE_TABLE_FULL_TABLE_NAME) // 指定左源表字段
            + " = ? OR " // OR条件连接
            + enclose(COL_RIGHT_SOURCE_TABLE_FULL_TABLE_NAME) // 指定右源表字段
            + " = ?"; // 使用参数占位符
    try (PreparedStatement preparedStatement = connection.prepareStatement(selectStatement)) { // 创建预处理语句对象
      String sourceTableFullTableName = getFullTableName(sourceNamespace, sourceTable); // 构建源表的完整表名
      preparedStatement.setString(1, sourceTableFullTableName); // 设置第1个参数：源表完整表名（匹配左源表）
      preparedStatement.setString(2, sourceTableFullTableName); // 设置第2个参数：源表完整表名（匹配右源表）
      try (ResultSet results = preparedStatement.executeQuery()) { // 执行查询并获取结果集
        List<VirtualTableInfo> ret = new ArrayList<>(); // 创建结果列表
        while (results.next()) { // 遍历结果集
          ret.add(createVirtualTableInfoFromResultSet(results)); // 将每条记录转换为VirtualTableInfo对象并添加到列表
        }
        return ret; // 返回虚拟表信息列表
      }
    }
  }

  private VirtualTableInfo createVirtualTableInfoFromResultSet(ResultSet results) // 从数据库查询结果集创建VirtualTableInfo对象的私有方法
      throws SQLException {
    String fullTableName = results.getString(COL_FULL_TABLE_NAME); // 从结果集获取虚拟表的完整表名
    String namespace = fullTableName.substring(0, fullTableName.indexOf('.')); // 从完整表名中提取命名空间（点号之前的部分）
    String table = fullTableName.substring(fullTableName.indexOf('.') + 1); // 从完整表名中提取表名（点号之后的部分）
    String leftSourceTableFullTableName = results.getString(COL_LEFT_SOURCE_TABLE_FULL_TABLE_NAME); // 从结果集获取左源表的完整表名
    String rightSourceTableFullTableName = // 从结果集获取右源表的完整表名
        results.getString(COL_RIGHT_SOURCE_TABLE_FULL_TABLE_NAME);
    VirtualTableJoinType joinType = VirtualTableJoinType.valueOf(results.getString(COL_JOIN_TYPE)); // 从结果集获取连接类型并转换为枚举值

    String leftSourceNamespace = // 从左源表完整表名中提取命名空间
        leftSourceTableFullTableName.substring(0, leftSourceTableFullTableName.indexOf('.'));
    String leftSourceTable = // 从左源表完整表名中提取表名
        leftSourceTableFullTableName.substring(leftSourceTableFullTableName.indexOf('.') + 1);
    String rightSourceNamespace = // 从右源表完整表名中提取命名空间
        rightSourceTableFullTableName.substring(0, rightSourceTableFullTableName.indexOf('.'));
    String rightSourceTable = // 从右源表完整表名中提取表名
        rightSourceTableFullTableName.substring(rightSourceTableFullTableName.indexOf('.') + 1);

    return new VirtualTableInfo() { // 创建VirtualTableInfo的匿名实现并返回
      @Override
      public String getNamespaceName() { // 实现获取虚拟表命名空间的方法
        return namespace; // 返回虚拟表的命名空间
      }

      @Override
      public String getTableName() { // 实现获取虚拟表名称的方法
        return table; // 返回虚拟表的名称
      }

      @Override
      public String getLeftSourceNamespaceName() { // 实现获取左源表命名空间的方法
        return leftSourceNamespace; // 返回左源表的命名空间
      }

      @Override
      public String getLeftSourceTableName() { // 实现获取左源表名称的方法
        return leftSourceTable; // 返回左源表的名称
      }

      @Override
      public String getRightSourceNamespaceName() { // 实现获取右源表命名空间的方法
        return rightSourceNamespace; // 返回右源表的命名空间
      }

      @Override
      public String getRightSourceTableName() { // 实现获取右源表名称的方法
        return rightSourceTable; // 返回右源表的名称
      }

      @Override
      public VirtualTableJoinType getJoinType() { // 实现获取连接类型的方法
        return joinType; // 返回虚拟表的连接类型
      }
    };
  }

  Set<String> getNamespaceTableNames(Connection connection, String namespace) throws SQLException { // 获取指定命名空间下所有虚拟表的表名集合
    if (!internalTableExists(connection, metadataSchema, TABLE_NAME)) { // 检查虚拟表元数据表是否存在
      return Collections.emptySet(); // 如果表不存在，返回空集合
    }

    String selectTablesOfNamespaceStatement = // 构建查询语句
        "SELECT " // 查询关键字
            + enclose(COL_FULL_TABLE_NAME) // 查询虚拟表完整表名字段
            + " FROM " // FROM关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 指定查询的表
            + " WHERE " // WHERE条件开始
            + enclose(COL_FULL_TABLE_NAME) // 指定条件字段为虚拟表完整表名
            + " LIKE ?"; // 使用LIKE进行模糊匹配
    try (PreparedStatement preparedStatement = // 创建预处理语句对象
        connection.prepareStatement(selectTablesOfNamespaceStatement)) {
      String prefix = namespace + "."; // 构建命名空间前缀（格式为namespace.）
      preparedStatement.setString(1, prefix + "%"); // 设置参数：命名空间前缀加上通配符%，匹配该命名空间下的所有表
      try (ResultSet results = preparedStatement.executeQuery()) { // 执行查询并获取结果集
        Set<String> tableNames = new HashSet<>(); // 创建表名集合
        while (results.next()) { // 遍历结果集
          String tableName = results.getString(COL_FULL_TABLE_NAME).substring(prefix.length()); // 从完整表名中提取表名（去掉命名空间前缀）
          tableNames.add(tableName); // 将表名添加到集合中
        }
        return tableNames; // 返回表名集合
      }
    }
  }

  Set<String> getNamespaceNamesOfExistingTables(Connection connection) throws SQLException { // 获取所有存在虚拟表的命名空间名称集合
    if (!internalTableExists(connection, metadataSchema, TABLE_NAME)) { // 检查虚拟表元数据表是否存在
      return Collections.emptySet(); // 如果表不存在，返回空集合
    }

    String selectAllTableNames = // 构建查询语句
        "SELECT " // 查询关键字
            + enclose(COL_FULL_TABLE_NAME) // 查询虚拟表完整表名字段
            + " FROM " // FROM关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME); // 指定查询的表
    try (Statement stmt = connection.createStatement(); // 创建Statement对象
        ResultSet rs = stmt.executeQuery(selectAllTableNames)) { // 执行查询并获取结果集
      Set<String> namespaceOfExistingTables = new HashSet<>(); // 创建命名空间集合
      while (rs.next()) { // 遍历结果集
        String fullTableName = rs.getString(COL_FULL_TABLE_NAME); // 获取虚拟表的完整表名
        String namespaceName = fullTableName.substring(0, fullTableName.indexOf('.')); // 从完整表名中提取命名空间
        namespaceOfExistingTables.add(namespaceName); // 将命名空间添加到集合中
      }
      return namespaceOfExistingTables; // 返回命名空间集合
    }
  }

  private String getTextType(int charLength, boolean isKey) { // 根据数据库引擎获取文本类型的私有方法
    return rdbEngine.getTextType(charLength, isKey); // 委托给RdbEngineStrategy获取特定数据库的文本类型
  }

  private void createTable(Connection connection, String createTableStatement, boolean ifNotExists) // 执行创建表操作的私有方法
      throws SQLException {
    String stmt = createTableStatement; // 保存原始SQL语句
    if (ifNotExists) { // 如果需要使用IF NOT EXISTS语法
      stmt = rdbEngine.tryAddIfNotExistsToCreateTableSql(createTableStatement); // 尝试为SQL语句添加IF NOT EXISTS子句（某些数据库不支持）
    }
    try {
      execute(connection, stmt); // 执行创建表的SQL语句
    } catch (SQLException e) { // 捕获SQL异常
      // Suppress the exception thrown when the table already exists
      if (!(ifNotExists && rdbEngine.isDuplicateTableError(e))) { // 如果不是表已存在的错误，则重新抛出异常
        throw e; // 重新抛出异常
      }
    }
  }

  private boolean internalTableExists(Connection connection, String namespace, String table) // 检查内部表是否存在的私有方法，通过执行查询来判断
      throws SQLException {
    String fullTableName = encloseFullTableName(namespace, table); // 构建完整的表名（包含标识符包装）
    String sql = rdbEngine.internalTableExistsCheckSql(fullTableName); // 获取用于检查表是否存在的SQL语句
    try {
      execute(connection, sql); // 执行检查SQL语句
      return true; // 如果执行成功，说明表存在
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the table does not exist when executing the select
      // query
      if (rdbEngine.isUndefinedTableError(e)) { // 如果是表不存在的错误
        return false; // 返回false表示表不存在
      }
      throw e; // 其他异常重新抛出
    }
  }

  private void deleteTable(Connection connection, String fullTableName) throws SQLException { // 删除表的私有方法
    String dropTableStatement = "DROP TABLE " + fullTableName; // 构建删除表的SQL语句

    execute(connection, dropTableStatement); // 执行删除表操作
  }

  private String enclose(String name) { // 包装标识符的私有方法，根据数据库引擎添加适当的引号
    return rdbEngine.enclose(name); // 委托给RdbEngineStrategy进行标识符包装
  }

  private String encloseFullTableName(String schema, String table) { // 包装完整表名的私有方法，包含schema和表名
    return rdbEngine.encloseFullTableName(schema, table); // 委托给RdbEngineStrategy进行完整表名包装
  }
}
