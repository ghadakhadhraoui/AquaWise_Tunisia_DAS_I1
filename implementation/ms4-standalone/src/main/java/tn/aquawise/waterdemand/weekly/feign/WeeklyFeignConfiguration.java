package tn.aquawise.waterdemand.weekly.feign;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("weekly-plans & weekly-feign")
@EnableFeignClients(clients = {CropSuitabilityClient.class, FarmPlotClient.class, AgroEnvironmentClient.class})
class WeeklyFeignConfiguration {}
