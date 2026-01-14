package com.scalar.db.storage.jdbc; // 包声明，定义该测试类所属的包路径

import static com.scalar.db.storage.jdbc.RdbEngine.DB2; // 静态导入DB2枚举常量，用于简化代码引用
import static com.scalar.db.storage.jdbc.RdbEngine.MYSQL; // 静态导入MYSQL枚举常量，用于简化代码引用
import static com.scalar.db.storage.jdbc.RdbEngine.ORACLE; // 静态导入ORACLE枚举常量，用于简化代码引用
import static com.scalar.db.storage.jdbc.RdbEngine.POSTGRESQL; // 静态导入POSTGRESQL枚举常量，用于简化代码引用
import static com.scalar.db.storage.jdbc.RdbEngine.SQL_SERVER; // 静态导入SQL_SERVER枚举常量，用于简化代码引用
import static org.assertj.core.api.Assertions.assertThat; // 静态导入断言方法，用于测试验证
import static org.assertj.core.api.Assertions.catchThrowable; // 静态导入异常捕获方法，用于测试异常场景

import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，用于定义列的数据类型
import java.sql.JDBCType; // 导入JDBC类型枚举，表示数据库列的JDBC类型
import java.util.HashMap; // 导入HashMap类，用于存储键值对映射
import java.util.Map; // 导入Map接口，定义映射集合类型
import java.util.Objects; // 导入Objects工具类，用于equals和hashCode方法
import javax.annotation.Nullable; // 导入Nullable注解，标记可空参数或返回值
import javax.annotation.concurrent.Immutable; // 导入Immutable注解，标记不可变类
import org.junit.jupiter.api.BeforeAll; // 导入BeforeAll注解，标记在所有测试前执行一次的方法
import org.junit.jupiter.params.ParameterizedTest; // 导入ParameterizedTest注解，标记参数化测试方法
import org.junit.jupiter.params.provider.EnumSource; // 导入EnumSource注解，提供枚举类型的测试参数

public class RdbEngineTest { // 测试类，用于测试不同数据库引擎的数据类型映射逻辑
  private static final Map<RdbEngine, Map<Column, DataType>> DATA_TYPE_MAP = new HashMap<>(); // 静态映射表，存储各数据库引擎的列类型到ScalarDB数据类型的映射关系

  @BeforeAll // 注解标记该方法在所有测试执行前运行一次
  public static void beforeAll() { // 测试初始化方法，用于准备测试数据
    prepareDataTypeMap(); // 调用方法初始化数据类型映射表
  }

  @ParameterizedTest // 参数化测试注解，使用不同参数运行测试
  @EnumSource( // 枚举源注解，从RdbEngine枚举中获取测试参数
      value = RdbEngine.class, // 指定枚举类型为RdbEngine
      names = {"SQLITE"}, // 排除SQLITE数据库引擎
      mode = EnumSource.Mode.EXCLUDE) // 设置模式为排除模式
  public void getDataTypeForScalarDbTest(RdbEngine rdbEngineType) { // 测试方法，验证各数据库引擎的JDBC类型到ScalarDB类型的映射是否正确
    RdbEngineStrategy rdbEngine = RdbEngine.createRdbEngineStrategy(rdbEngineType); // 根据数据库引擎类型创建对应的策略对象

    DATA_TYPE_MAP // 获取指定数据库引擎的映射表
        .get(rdbEngineType) // 从映射表中取出该引擎的列类型映射
        .forEach( // 遍历所有映射条目进行测试
            (given, expected) -> { // Lambda表达式，given为输入列信息，expected为期望的ScalarDB类型
              String description = // 构造测试失败时的描述信息
                  String.format( // 格式化字符串
                      "database engine specific test failed: " // 错误信息前缀
                          + "%s, JDBCType = %s, type name = %s, column size = %d, digits = %dp, overrideDataType = %s", // 错误详情模板
                      rdbEngineType, // 数据库引擎类型
                      given.type, // JDBC类型
                      given.typeName, // 类型名称
                      given.columnSize, // 列大小
                      given.digits, // 小数位数
                      given.overrideDataType); // 覆盖类型
              if (expected != null) { // 如果期望的类型不为null，表示该类型应该能成功映射
                if (given.overrideDataType != null) { // 如果指定了覆盖类型
                  DataType actualWithAllowedOverride = // 调用方法获取实际映射类型（使用覆盖类型）
                      rdbEngine.getDataTypeForScalarDb( // 获取ScalarDB数据类型
                          given.type, // JDBC类型
                          given.typeName, // 类型名称
                          given.columnSize, // 列大小
                          given.digits, // 小数位数
                          "", // 列名（此处为空字符串）
                          given.overrideDataType); // 覆盖类型
                  assertThat(actualWithAllowedOverride).as(description).isEqualTo(expected); // 断言实际类型等于期望类型
                } else { // 如果没有指定覆盖类型
                  DataType actualWithoutOverride = // 调用方法获取实际映射类型（不使用覆盖类型）
                      rdbEngine.getDataTypeForScalarDb( // 获取ScalarDB数据类型
                          given.type, // JDBC类型
                          given.typeName, // 类型名称
                          given.columnSize, // 列大小
                          given.digits, // 小数位数
                          "", // 列名（此处为空字符串）
                          null); // 覆盖类型为null
                  assertThat(actualWithoutOverride).as(description).isEqualTo(expected); // 断言实际类型等于期望类型

                  // Overriding with the default type mapping should works as well // 注释说明：使用默认类型映射覆盖也应该有效
                  DataType actualWithOverrideSameAsDefault = // 调用方法获取实际映射类型（使用期望类型作为覆盖类型）
                      rdbEngine.getDataTypeForScalarDb( // 获取ScalarDB数据类型
                          given.type, // JDBC类型
                          given.typeName, // 类型名称
                          given.columnSize, // 列大小
                          given.digits, // 小数位数
                          "", // 列名（此处为空字符串）
                          expected); // 使用期望类型作为覆盖类型
                  assertThat(actualWithOverrideSameAsDefault).as(description).isEqualTo(expected); // 断言实际类型等于期望类型
                }
              } else { // 如果期望的类型为null，表示该类型应该抛出异常
                Throwable thrown = // 捕获方法调用时抛出的异常
                    catchThrowable( // 捕获可抛出对象
                        () -> // Lambda表达式，执行可能抛出异常的代码
                            rdbEngine.getDataTypeForScalarDb( // 获取ScalarDB数据类型
                                given.type, // JDBC类型
                                given.typeName, // 类型名称
                                given.columnSize, // 列大小
                                given.digits, // 小数位数
                                "", // 列名（此处为空字符串）
                                given.overrideDataType)); // 覆盖类型
                assertThat(thrown).as(description).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
              }
            });
  }

  private static void prepareDataTypeMap() { // 私有静态方法，准备各数据库引擎的数据类型映射表
    // init // 初始化映射表
    for (RdbEngine rdbEngine : RdbEngine.values()) { // 遍历所有数据库引擎枚举值
      DATA_TYPE_MAP.put(rdbEngine, new HashMap<>()); // 为每个数据库引擎创建一个空的映射表
    }

    // BOOLEAN // 布尔类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.BIT, "BIT", 1, 0), DataType.BOOLEAN); // MySQL的BIT类型映射为BOOLEAN
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.BIT, "bool", 1, 0), DataType.BOOLEAN); // PostgreSQL的bool类型映射为BOOLEAN
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.BIT, "bit", 1, 0), DataType.BOOLEAN); // SQL Server的bit类型映射为BOOLEAN
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.BOOLEAN, "BOOLEAN"), DataType.BOOLEAN); // DB2的BOOLEAN类型映射为BOOLEAN

    // INT // 整数类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.TINYINT, "TINYINT"), DataType.INT); // MySQL的TINYINT映射为INT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.SMALLINT, "SMALLINT"), DataType.INT); // MySQL的SMALLINT映射为INT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.INTEGER, "INT"), DataType.INT); // MySQL的INT映射为INT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.INTEGER, "INT UNSIGNED"), DataType.BIGINT); // MySQL的无符号INT映射为BIGINT
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.SMALLINT, "int2"), DataType.INT); // PostgreSQL的int2映射为INT
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.SMALLINT, "smallserial"), null); // PostgreSQL的smallserial不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.INTEGER, "int4"), DataType.INT); // PostgreSQL的int4映射为INT
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.INTEGER, "serial"), null); // PostgreSQL的serial不支持（映射为null）
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.INTEGER, "INT"), null); // Oracle的INT不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.SMALLINT, "smallint"), DataType.INT); // SQL Server的smallint映射为INT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.INTEGER, "int"), DataType.INT); // SQL Server的int映射为INT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.SMALLINT, "SMALLINT"), DataType.INT); // DB2的SMALLINT映射为INT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.INTEGER, "INT"), DataType.INT); // DB2的INT映射为INT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.BIGINT, "BIGINT"), DataType.BIGINT); // DB2的BIGINT映射为BIGINT

    // BIGINT // 大整数类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.BIGINT, "BIGINT"), DataType.BIGINT); // MySQL的BIGINT映射为BIGINT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.BIGINT, "BIGINT UNSIGNED"), null); // MySQL的无符号BIGINT不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.BIGINT, "bigint"), DataType.BIGINT); // PostgreSQL的bigint映射为BIGINT
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.BIGINT, "bigserial"), null); // PostgreSQL的bigserial不支持（映射为null）
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.BIGINT, "BIGINT"), null); // Oracle的BIGINT不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.BIGINT, "bigint"), DataType.BIGINT); // SQL Server的bigint映射为BIGINT

    // FLOAT // 浮点数类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.REAL, "FLOAT"), DataType.FLOAT); // MySQL的FLOAT映射为FLOAT
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.REAL, "float4"), DataType.FLOAT); // PostgreSQL的float4映射为FLOAT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.REAL, "BINARY_FLOAT"), DataType.FLOAT); // Oracle的BINARY_FLOAT映射为FLOAT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.REAL, "real"), DataType.FLOAT); // SQL Server的real映射为FLOAT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.REAL, "REAL", 24, 0), DataType.FLOAT); // DB2的REAL（精度24）映射为FLOAT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.REAL, "REAL", 10, 0), DataType.FLOAT); // DB2的REAL（精度10）映射为FLOAT

    // DOUBLE // 双精度浮点数类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.DOUBLE, "DOUBLE"), DataType.DOUBLE); // MySQL的DOUBLE映射为DOUBLE
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.DOUBLE, "float8"), DataType.DOUBLE); // PostgreSQL的float8映射为DOUBLE
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.DOUBLE, "money"), null); // PostgreSQL的money不支持（映射为null）
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.DOUBLE, "BINARY_DOUBLE"), DataType.DOUBLE); // Oracle的BINARY_DOUBLE映射为DOUBLE
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.FLOAT, "FLOAT", 53, 0), DataType.DOUBLE); // Oracle的FLOAT（精度53）映射为DOUBLE
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.FLOAT, "FLOAT", 54, 0), null); // Oracle的FLOAT（精度54）不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.DOUBLE, "real"), DataType.DOUBLE); // SQL Server的real映射为DOUBLE
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.DOUBLE, "DOUBLE", 53, 0), DataType.DOUBLE); // DB2的DOUBLE（精度53）映射为DOUBLE

    // TEXT // 文本类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.CHAR, "CHAR"), DataType.TEXT); // MySQL的CHAR映射为TEXT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.CHAR, "ENUM"), null); // MySQL的ENUM不支持（映射为null）
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.CHAR, "SET"), null); // MySQL的SET不支持（映射为null）
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.VARCHAR, "VARCHAR"), DataType.TEXT); // MySQL的VARCHAR映射为TEXT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.VARCHAR, "TINYTEXT"), DataType.TEXT); // MySQL的TINYTEXT映射为TEXT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.LONGVARCHAR, "TEXT"), DataType.TEXT); // MySQL的TEXT映射为TEXT
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.LONGVARCHAR, "JSON"), null); // MySQL的JSON不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.CHAR, "bpchar"), DataType.TEXT); // PostgreSQL的bpchar映射为TEXT
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.VARCHAR, "varchar"), DataType.TEXT); // PostgreSQL的varchar映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.CHAR, "CHAR"), DataType.TEXT); // Oracle的CHAR映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.CLOB, "CLOB"), DataType.TEXT); // Oracle的CLOB映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.VARCHAR, "VARCHAR2"), DataType.TEXT); // Oracle的VARCHAR2映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.NCHAR, "NCHAR"), DataType.TEXT); // Oracle的NCHAR映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.NCLOB, "NCLOB"), DataType.TEXT); // Oracle的NCLOB映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.NVARCHAR, "NVARCHAR"), DataType.TEXT); // Oracle的NVARCHAR映射为TEXT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.LONGVARCHAR, "LONG"), DataType.TEXT); // Oracle的LONG映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.CHAR, "char"), DataType.TEXT); // SQL Server的char映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.CHAR, "uniqueidentifier"), null); // SQL Server的uniqueidentifier不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.VARCHAR, "varchar"), DataType.TEXT); // SQL Server的varchar映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.NCHAR, "nchar"), DataType.TEXT); // SQL Server的nchar映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.NVARCHAR, "nvarchar"), DataType.TEXT); // SQL Server的nvarchar映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.LONGVARCHAR, "text"), DataType.TEXT); // SQL Server的text映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.LONGNVARCHAR, "ntext"), DataType.TEXT); // SQL Server的ntext映射为TEXT
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.LONGNVARCHAR, "xml"), null); // SQL Server的xml不支持（映射为null）
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.CHAR, "CHAR", 3, 0), DataType.TEXT); // DB2的CHAR（长度3）映射为TEXT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.VARCHAR, "VARCHAR", 512, 0), DataType.TEXT); // DB2的VARCHAR（长度512）映射为TEXT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.CLOB, "CLOB", 1048576, 0), DataType.TEXT); // DB2的CLOB（长度1048576）映射为TEXT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.CHAR, "GRAPHIC", 3, 0), DataType.TEXT); // DB2的GRAPHIC（长度3）映射为TEXT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.VARCHAR, "VARGRAPHIC", 512, 0), DataType.TEXT); // DB2的VARGRAPHIC（长度512）映射为TEXT
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.CLOB, "DCLOB", 512, 10), DataType.TEXT); // DB2的DCLOB（长度512，精度10）映射为TEXT

    // BLOB // 二进制大对象类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.BINARY, "BINARY"), DataType.BLOB); // MySQL的BINARY映射为BLOB
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.BINARY, "GEOMETRY"), null); // MySQL的GEOMETRY不支持（映射为null）
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.LONGVARBINARY, "BLOB"), DataType.BLOB); // MySQL的BLOB映射为BLOB
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.BINARY, "bytea"), DataType.BLOB); // PostgreSQL的bytea映射为BLOB
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.BLOB, "BLOB"), DataType.BLOB); // Oracle的BLOB映射为BLOB
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.VARBINARY, "RAW"), DataType.BLOB); // Oracle的RAW映射为BLOB
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.LONGVARBINARY, "LONG RAW"), DataType.BLOB); // Oracle的LONG RAW映射为BLOB
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.BINARY, "binary"), DataType.BLOB); // SQL Server的binary映射为BLOB
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.BINARY, "timestamp"), null); // SQL Server的timestamp不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.VARBINARY, "varbinary"), DataType.BLOB); // SQL Server的varbinary映射为BLOB
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.BINARY, "BINARY", 5, 0), DataType.BLOB); // DB2的BINARY（长度5）映射为BLOB
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.BINARY, "VARBINARY", 512, 0), DataType.BLOB); // DB2的VARBINARY（长度512）映射为BLOB
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.BLOB, "BLOB", 1024, 0), DataType.BLOB); // DB2的BLOB（长度1024）映射为BLOB
    DATA_TYPE_MAP // DB2的二进制字符类型映射
        .get(DB2) // 获取DB2的映射表
        .put(new Column(JDBCType.BINARY, "CHAR () FOR BIT DATA", 5, 0), DataType.BLOB); // DB2的CHAR FOR BIT DATA（长度5）映射为BLOB
    DATA_TYPE_MAP // DB2的可变二进制字符类型映射
        .get(DB2) // 获取DB2的映射表
        .put(new Column(JDBCType.BINARY, "VARCHAR () FOR BIT DATA", 512, 0), DataType.BLOB); // DB2的VARCHAR FOR BIT DATA（长度512）映射为BLOB

    // NUMERIC/DECIMAL // 数值类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.NUMERIC, "NUMERIC"), null); // MySQL的NUMERIC不支持（映射为null）
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.DECIMAL, "DECIMAL"), null); // MySQL的DECIMAL不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.NUMERIC, "numeric"), null); // PostgreSQL的numeric不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.DECIMAL, "decimal"), null); // PostgreSQL的decimal不支持（映射为null）
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.NUMERIC, "NUMBER", 15, 0), DataType.BIGINT); // Oracle的NUMBER（精度15，小数位0）映射为BIGINT
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.NUMERIC, "NUMBER", 15, 2), DataType.DOUBLE); // Oracle的NUMBER（精度15，小数位2）映射为DOUBLE
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.NUMERIC, "NUMBER", 16, 0), null); // Oracle的NUMBER（精度16，小数位0）不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.NUMERIC, "numeric"), null); // SQL Server的numeric不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.DECIMAL, "decimal"), null); // SQL Server的decimal不支持（映射为null）
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.DECIMAL, "DECIMAL"), null); // DB2的DECIMAL不支持（映射为null）

    // DATE/TIME/TIMESTAMP // 日期时间类型映射配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.DATE, "DATE"), DataType.DATE); // MySQL的DATE映射为DATE
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.DATE, "YEAR"), null); // MySQL的YEAR不支持（映射为null）
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.TIME, "TIME"), DataType.TIME); // MySQL的TIME映射为TIME
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.TIMESTAMP, "DATETIME"), DataType.TIMESTAMP); // MySQL的DATETIME映射为TIMESTAMP
    DATA_TYPE_MAP // MySQL的带时区时间戳映射
        .get(MYSQL) // 获取MySQL的映射表
        .put( // 添加映射条目
            new Column(JDBCType.TIMESTAMP, "DATETIME", DataType.TIMESTAMPTZ), DataType.TIMESTAMPTZ); // MySQL的DATETIME（覆盖类型为TIMESTAMPTZ）映射为TIMESTAMPTZ
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.TIMESTAMP, "TIMESTAMP"), DataType.TIMESTAMPTZ); // MySQL的TIMESTAMP映射为TIMESTAMPTZ
    DATA_TYPE_MAP // MySQL的时间戳覆盖类型测试
        .get(MYSQL) // 获取MySQL的映射表
        .put(new Column(JDBCType.TIMESTAMP, "TIMESTAMP", DataType.TIMESTAMP), null); // MySQL的TIMESTAMP（覆盖类型为TIMESTAMP）不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.DATE, "date"), DataType.DATE); // PostgreSQL的date映射为DATE
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.TIME, "time"), DataType.TIME); // PostgreSQL的time映射为TIME
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.TIME, "timetz"), null); // PostgreSQL的timetz不支持（映射为null）
    DATA_TYPE_MAP // PostgreSQL的时间戳映射
        .get(POSTGRESQL) // 获取PostgreSQL的映射表
        .put(new Column(JDBCType.TIMESTAMP, "timestamp"), DataType.TIMESTAMP); // PostgreSQL的timestamp映射为TIMESTAMP
    DATA_TYPE_MAP // PostgreSQL的带时区时间戳映射
        .get(POSTGRESQL) // 获取PostgreSQL的映射表
        .put(new Column(JDBCType.TIMESTAMP, "timestamptz"), DataType.TIMESTAMPTZ); // PostgreSQL的timestamptz映射为TIMESTAMPTZ
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.TIMESTAMP, "DATE"), DataType.DATE); // Oracle的DATE映射为DATE
    DATA_TYPE_MAP // Oracle的DATE覆盖为TIME类型映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.TIMESTAMP, "DATE", DataType.TIME), DataType.TIME); // Oracle的DATE（覆盖类型为TIME）映射为TIME
    DATA_TYPE_MAP // Oracle的DATE覆盖为TIMESTAMP类型映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.TIMESTAMP, "DATE", DataType.TIMESTAMP), DataType.TIMESTAMP); // Oracle的DATE（覆盖类型为TIMESTAMP）映射为TIMESTAMP
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.TIMESTAMP, "TIMESTAMP"), DataType.TIMESTAMP); // Oracle的TIMESTAMP映射为TIMESTAMP
    DATA_TYPE_MAP // Oracle的TIMESTAMP覆盖为TIME类型映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.TIMESTAMP, "TIMESTAMP", DataType.TIME), DataType.TIME); // Oracle的TIMESTAMP（覆盖类型为TIME）映射为TIME
    DATA_TYPE_MAP // Oracle的带时区时间戳映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.OTHER, "TIMESTAMP WITH TIME ZONE"), DataType.TIMESTAMPTZ); // Oracle的TIMESTAMP WITH TIME ZONE映射为TIMESTAMPTZ
    DATA_TYPE_MAP // Oracle的带精度带时区时间戳映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.OTHER, "TIMESTAMP(3) WITH TIME ZONE"), DataType.TIMESTAMPTZ); // Oracle的TIMESTAMP(3) WITH TIME ZONE映射为TIMESTAMPTZ
    DATA_TYPE_MAP // Oracle的本地时区时间戳映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.OTHER, "TIMESTAMP WITH LOCAL TIME ZONE"), DataType.TIMESTAMPTZ); // Oracle的TIMESTAMP WITH LOCAL TIME ZONE映射为TIMESTAMPTZ
    DATA_TYPE_MAP // Oracle的带精度本地时区时间戳映射
        .get(ORACLE) // 获取Oracle的映射表
        .put(new Column(JDBCType.OTHER, "TIMESTAMP(1) WITH LOCAL TIME ZONE"), DataType.TIMESTAMPTZ); // Oracle的TIMESTAMP(1) WITH LOCAL TIME ZONE映射为TIMESTAMPTZ
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.DATE, "date"), DataType.DATE); // SQL Server的date映射为DATE
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.TIME, "time"), DataType.TIME); // SQL Server的time映射为TIME
    DATA_TYPE_MAP // SQL Server的datetime映射
        .get(SQL_SERVER) // 获取SQL Server的映射表
        .put(new Column(JDBCType.TIMESTAMP, "datetime"), DataType.TIMESTAMP); // SQL Server的datetime映射为TIMESTAMP
    DATA_TYPE_MAP // SQL Server的datetime2映射
        .get(SQL_SERVER) // 获取SQL Server的映射表
        .put(new Column(JDBCType.TIMESTAMP, "datetime2"), DataType.TIMESTAMP); // SQL Server的datetime2映射为TIMESTAMP
    DATA_TYPE_MAP // SQL Server的smalldatetime映射
        .get(SQL_SERVER) // 获取SQL Server的映射表
        .put(new Column(JDBCType.TIMESTAMP, "smalldatetime"), DataType.TIMESTAMP); // SQL Server的smalldatetime映射为TIMESTAMP
    DATA_TYPE_MAP // SQL Server的带时区datetimeoffset映射
        .get(SQL_SERVER) // 获取SQL Server的映射表
        .put(new Column(JDBCType.OTHER, "datetimeoffset"), DataType.TIMESTAMPTZ); // SQL Server的datetimeoffset映射为TIMESTAMPTZ
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.DATE, "DATE"), DataType.DATE); // DB2的DATE映射为DATE
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.TIME, "TIME"), DataType.TIME); // DB2的TIME映射为TIME
    DATA_TYPE_MAP // DB2的TIMESTAMP覆盖为TIME类型映射
        .get(DB2) // 获取DB2的映射表
        .put(new Column(JDBCType.TIMESTAMP, "TIMESTAMP", DataType.TIME), DataType.TIME); // DB2的TIMESTAMP（覆盖类型为TIME）映射为TIME
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.TIMESTAMP, "TIMESTAMP"), DataType.TIMESTAMP); // DB2的TIMESTAMP映射为TIMESTAMP
    DATA_TYPE_MAP // DB2的TIMESTAMP覆盖为TIMESTAMPTZ类型映射
        .get(DB2) // 获取DB2的映射表
        .put( // 添加映射条目
            new Column(JDBCType.TIMESTAMP, "TIMESTAMP", DataType.TIMESTAMPTZ), // DB2的TIMESTAMP（覆盖类型为TIMESTAMPTZ）
            DataType.TIMESTAMPTZ); // 映射为TIMESTAMPTZ

    // Other unsupported data types // 其他不支持的数据类型配置
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.BIT, "BIT", 8, 0), null); // MySQL的BIT（长度8）不支持（映射为null）
    DATA_TYPE_MAP.get(MYSQL).put(new Column(JDBCType.OTHER, ""), null); // MySQL的未知类型不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.BIT, "bit", 8, 0), null); // PostgreSQL的bit（长度8）不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.SQLXML, ""), null); // PostgreSQL的SQLXML不支持（映射为null）
    DATA_TYPE_MAP.get(POSTGRESQL).put(new Column(JDBCType.OTHER, ""), null); // PostgreSQL的未知类型不支持（映射为null）
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.OTHER, ""), null); // Oracle的未知类型不支持（映射为null）
    DATA_TYPE_MAP.get(ORACLE).put(new Column(JDBCType.ROWID, "ROWID"), null); // Oracle的ROWID不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.BIT, "BIT", 8, 0), null); // SQL Server的BIT（长度8）不支持（映射为null）
    DATA_TYPE_MAP.get(SQL_SERVER).put(new Column(JDBCType.OTHER, ""), null); // SQL Server的未知类型不支持（映射为null）
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.OTHER, "DECFLOAT"), null); // DB2的DECFLOAT不支持（映射为null）
    DATA_TYPE_MAP.get(DB2).put(new Column(JDBCType.OTHER, "XML"), null); // DB2的XML不支持（映射为null）
  }

  @Immutable // 注解标记该类为不可变类
  private static class Column { // 私有静态内部类，表示数据库列的元数据信息
    final JDBCType type; // JDBC类型，表示列的JDBC数据类型
    final String typeName; // 类型名称，表示数据库特定的类型名称
    final int columnSize; // 列大小，表示列的长度或精度
    final int digits; // 小数位数，表示数值类型的小数位数
    @Nullable final DataType overrideDataType; // 覆盖类型，可选的ScalarDB数据类型，用于强制指定映射类型

    Column( // 全参数构造函数
        JDBCType type, // JDBC类型参数
        String typeName, // 类型名称参数
        int columnSize, // 列大小参数
        int digits, // 小数位数参数
        @Nullable DataType overrideDataType) { // 覆盖类型参数
      this.type = type; // 初始化JDBC类型字段
      this.typeName = typeName; // 初始化类型名称字段
      this.columnSize = columnSize; // 初始化列大小字段
      this.digits = digits; // 初始化小数位数字段
      this.overrideDataType = overrideDataType; // 初始化覆盖类型字段
    }

    Column(JDBCType type, String typeName, @Nullable DataType overrideDataType) { // 三参数构造函数，列大小和小数位数默认为0
      this(type, typeName, 0, 0, overrideDataType); // 调用全参数构造函数，列大小和小数位数设为0
    }

    Column(JDBCType type, String typeName, int columnSize, int digits) { // 四参数构造函数，覆盖类型默认为null
      this(type, typeName, columnSize, digits, null); // 调用全参数构造函数，覆盖类型设为null
    }

    Column(JDBCType type, String typeName) { // 两参数构造函数，列大小、小数位数和覆盖类型使用默认值
      this(type, typeName, 0, 0, null); // 调用全参数构造函数，列大小和小数位数设为0，覆盖类型设为null
    }

    @Override // 重写Object类的equals方法
    public boolean equals(Object o) { // 判断两个Column对象是否相等
      if (o == this) { // 如果引用相同，直接返回true
        return true;
      }
      if (!(o instanceof Column)) { // 如果对象不是Column类型，返回false
        return false;
      }
      Column other = (Column) o; // 将对象转换为Column类型
      return (type.equals(other.type) // 比较JDBC类型是否相等
          && typeName.equals(other.typeName) // 比较类型名称是否相等
          && columnSize == other.columnSize // 比较列大小是否相等
          && digits == other.digits); // 比较小数位数是否相等
    }

    @Override // 重写Object类的hashCode方法
    public int hashCode() { // 计算Column对象的哈希码
      return Objects.hash(type, typeName, columnSize, digits, overrideDataType); // 使用Objects工具类计算所有字段的哈希码
    }

    @Override // 重写Object类的toString方法
    public String toString() { // 返回Column对象的字符串表示
      return String.format( // 格式化字符串
          "ColumnMetadata { JDBCType: %s typeName: %s columnSize: %d digits: %s }", // 格式模板
          type, typeName, columnSize, digits); // 格式化参数
    }
  }
}
