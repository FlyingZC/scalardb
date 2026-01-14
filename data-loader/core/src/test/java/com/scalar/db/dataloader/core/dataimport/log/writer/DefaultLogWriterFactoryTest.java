package com.scalar.db.dataloader.core.dataimport.log.writer; // 包声明，定义测试类所在的包路径

import com.scalar.db.dataloader.core.dataimport.log.ImportLoggerConfig; // 导入日志记录器配置类，用于构建配置对象
import java.io.File; // 导入File类，用于文件操作
import java.io.IOException; // 导入IOException类，处理IO异常
import java.nio.file.Paths; // 导入Paths类，用于路径操作
import org.junit.jupiter.api.AfterEach; // 导入AfterEach注解，用于在每个测试方法后执行清理
import org.junit.jupiter.api.Assertions; // 导入Assertions类，用于断言测试结果
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法

class DefaultLogWriterFactoryTest { // 测试类，用于测试DefaultLogWriterFactory的功能，验证日志写入器工厂的正确性

  String filePath = Paths.get("").toAbsolutePath() + "/sample.log"; // 定义测试用的日志文件路径，获取当前绝对路径并拼接文件名
  DefaultLogWriterFactory defaultLogWriterFactory; // 声明默认日志写入器工厂对象，用于测试

  @AfterEach // 注解标记此方法在每个测试方法执行后运行，用于清理测试环境
  void removeFileIfCreated() { // 清理方法，删除测试过程中创建的文件，防止残留文件影响后续测试
    File file = new File(filePath); // 根据文件路径创建File对象
    if (file.exists()) { // 判断文件是否存在
      file.deleteOnExit(); // 如果文件存在，设置JVM退出时删除该文件，确保测试环境清理
    } // 结束if判断语句
  } // 结束清理方法

  @Test // 注解标记此方法为测试方法，验证工厂类创建日志写入器的功能
  void createLogWriter_withValidLocalLogFilePath_shouldReturnLocalFileLogWriterObject() // 测试方法，验证使用有效的本地日志文件路径时，工厂类应返回LocalFileLogWriter对象
      throws IOException { // 方法声明可能抛出IOException异常
    defaultLogWriterFactory = // 初始化默认日志写入器工厂
        new DefaultLogWriterFactory( // 创建DefaultLogWriterFactory实例
            ImportLoggerConfig.builder() // 使用构建器模式创建ImportLoggerConfig对象
                .prettyPrint(false) // 设置不美化输出格式
                .isLogSuccessRecordsEnabled(false) // 设置不记录成功的记录
                .isLogRawSourceRecordsEnabled(false) // 设置不记录原始源记录
                .logDirectoryPath("path") // 设置日志目录路径
                .build()); // 构建配置对象
    LogWriter logWriter = defaultLogWriterFactory.createLogWriter(filePath); // 调用工厂方法创建日志写入器，传入文件路径
    Assertions.assertEquals(LocalFileLogWriter.class, logWriter.getClass()); // 断言创建的日志写入器类型为LocalFileLogWriter类
    logWriter.close(); // 关闭日志写入器，释放资源
  } // 结束测试方法
} // 结束测试类
