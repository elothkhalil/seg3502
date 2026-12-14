package ca.cairn.carhms.infrastructure
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import java.net.InetSocketAddress
import java.time.Instant
class WeatherAdapterTest {
 @Test fun `adapter queries coordinates and survives a real connection failure`() {
   val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0);var query=""
   server.createContext("/forecast"){exchange->query=exchange.requestURI.query;val body="""{"daily":{"weather_code":[63]}}""".toByteArray();exchange.sendResponseHeaders(200,body.size.toLong());exchange.responseBody.use {it.write(body)}}
   server.start()
   try {
     val state=RuntimeState(true);val adapter=OpenMeteoWeather(jacksonObjectMapper(),state,"http://127.0.0.1:${server.address.port}/forecast")
     assertEquals("RAIN",adapter.forecast("45.42,-75.7",Instant.now().plusSeconds(86400)));assertTrue(query.contains("latitude=45.42"));assertTrue(query.contains("longitude=-75.7"))
     state.weatherOffline(true);assertNull(adapter.forecast("45.42,-75.7",Instant.now().plusSeconds(86400)));assertTrue(state.weatherState.contains("Indisponible"))
   }finally{server.stop(0)}
 }
}
