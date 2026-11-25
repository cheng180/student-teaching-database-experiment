package org.example.dbex.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 *  1. @MapperScan      扫描 Mapper 接口，省去每个接口都写 @Mapper（此处两者都保留，稳妥起见）
 *  2. 分页插件         支持 selectPage(Page, Wrapper)，SQL 会自动加 LIMIT
 *  3. 防全表更新删除   拦截没有 WHERE 条件的 UPDATE/DELETE，避免误操作
 */
@Configuration
@MapperScan("org.example.dbex.mapper")
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 分页插件：必须指定 DbType，否则方言推断可能出错
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));

        // 防全表更新/删除插件：没有 WHERE 条件的 DML 会被拦下
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());

        return interceptor;
    }
}
