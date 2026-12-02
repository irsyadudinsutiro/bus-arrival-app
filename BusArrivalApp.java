import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;


public class BusArrivalApp {
    
    static class BusArrivalResponse{
        String BusStopCode;
        List<Service> Services;
    }

    static class Service {
        String ServiceNo;
        String Operator;
        Bus NextBus;
        Bus NextBus2;
        Bus NextBus3;
    }

    static class Bus {
        String OriginCode;
        String DestinationCode;
        String EstimatedArrival;
        int Monitored;
        String Latitude;
        String Longitude;
        String VisitNumber;
        String Load;
        String Feature;
        String Type;
    }

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("LTA_API_KEY");
        if (apiKey == null){
            System.out.println("LTA_API_KEY is not set");
            return;
        }

        String url = "https://datamall2.mytransport.sg/ltaodataservice/v3/BusArrival?BusStopCode=59141";
        HttpClient client = HttpClient.newHttpClient();

        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url))
                .headers("AccountKey", apiKey, "accept", "application/json")
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        HttpResponse<String> response;
        try {response = client.send(request,
                HttpResponse.BodyHandlers.ofString());
            } catch (IOException e) {
                System.out.println("Request failed: " + e.getMessage());
                return;
            }

        System.out.println("Response Status Code: " + response.statusCode());
            
        if (response.statusCode() != 200) {
                System.out.println("Unexpected response, stopping.");
                return;
            }

        String json = response.body();

        Gson gson = new Gson();
        BusArrivalResponse data;
        try{
            data = gson.fromJson(json,BusArrivalResponse.class);
        } catch (JsonSyntaxException e) {
            System.out.println("Could not read JSON: " + e.getMessage());
            return;
        }
        
        if (data == null || data.Services == null || data.Services.isEmpty()) {
        System.out.println("No bus data returned (buses may not be in service).");
        return;
    }
        Path file = Path.of("bus_arrival.dat");
        boolean isNewFile = !Files.exists(file);

        OffsetDateTime fetchedAt = OffsetDateTime.now(ZoneId.of("Asia/Singapore"));
        String date = fetchedAt.toLocalDate().toString();
        String time = fetchedAt.format(DateTimeFormatter.ofPattern("HH:mm:ss"));

        String metadata = "METADATA" + "|" + "ServiceNo" + "|" + "Date" + "|" + "Time" + "|" + "Operator" + "|" +"NextBus" + "|" + "EstimatedArrival" + "|" + "Load"+ "|" + "Feature" + "|" + "Type";
        List<String> lines = new ArrayList<>();
        if (isNewFile){
            lines.add(metadata);
        }
        int rowCount = 0;
        for(Service s: data.Services){
            Bus[] buses = {s.NextBus,s.NextBus2,s.NextBus3};
            for(int i =0; i <buses.length; i++) {
                Bus b = buses[i];

                if (b == null || b.EstimatedArrival == null || b.EstimatedArrival.isEmpty()) {
                    continue;
                }
                OffsetDateTime arrival = OffsetDateTime.parse(b.EstimatedArrival);
                long minutes = Duration.between(OffsetDateTime.now(), arrival).toMinutes();
                String merge = "MERGE" + "|"+ s.ServiceNo + "|"+ date + "|" + time + "|" + s.Operator + "|" + "Bus " + (i+1) + "|" + minutes + " Minutes" + "|" + b.Load + "|" + b.Feature + "|" + b.Type;
                lines.add(merge);
                rowCount++;
            }
        }

        try{
        Files.write(file, lines,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        if (isNewFile) {
            System.out.println("Saved " + (lines.size() - 1) + " rows to BusArrival.dat");
        } else {
            System.out.println("Added " + rowCount + " rows to " + file);
        }
        
        } catch (IOException e) {
            System.out.println("Could not write file: " + e.getMessage());
        }
    }
}