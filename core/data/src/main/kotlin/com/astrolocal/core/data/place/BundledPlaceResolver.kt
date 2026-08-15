package com.astrolocal.core.data.place

import com.astrolocal.core.model.GeoCoordinates
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.cos

/**
 * Place lookup from a curated list bundled in the app.
 *
 * Offline by design: birth details are the most personal data the app holds, and sending
 * them to a geocoding API would undo the reason for running everything locally.
 *
 * The list is deliberately small — a few hundred well-known places rather than the full
 * GeoNames dump — because it has to live in memory. Swapping in a prebuilt SQLite index
 * built from `cities500` is the upgrade path and needs no change above this interface;
 * see docs/geodata.md.
 *
 * Each row carries an IANA zone id rather than a fixed UTC offset, so `java.time` resolves
 * the *historical* offset for the birth date. That distinction is what makes charts for
 * pre-1970 births, or births during a DST changeover, come out right.
 */
@Singleton
class BundledPlaceResolver @Inject constructor() : PlaceResolver {

    private val places: List<Place> by lazy { RAW.map(::parse) }

    override suspend fun search(query: String, limit: Int): List<Place> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) {
            return places.sortedByDescending { it.population }.take(limit)
        }

        return places
            .filter { it.name.lowercase(Locale.ROOT).contains(needle) }
            .sortedWith(
                // Prefix matches first, then by population, so "del" finds Delhi before
                // somewhere that merely contains the letters.
                compareByDescending<Place> { it.name.lowercase(Locale.ROOT).startsWith(needle) }
                    .thenByDescending { it.population },
            )
            .take(limit)
    }

    override suspend fun zoneAt(coordinates: GeoCoordinates): ZoneId? =
        places.minByOrNull { distanceSquared(it.coordinates, coordinates) }?.zoneId

    /**
     * Squared great-circle-ish distance, good enough for nearest-city matching.
     *
     * Longitude degrees shrink toward the poles, hence the cosine factor; without it a
     * high-latitude lookup would drift east or west.
     */
    private fun distanceSquared(a: GeoCoordinates, b: GeoCoordinates): Double {
        val dLat = a.latitude - b.latitude
        val dLon = (a.longitude - b.longitude) * cos(Math.toRadians((a.latitude + b.latitude) / 2))
        return dLat * dLat + dLon * dLon
    }

    private fun parse(row: String): Place {
        val parts = row.split('|')
        return Place(
            name = parts[0],
            adminRegion = parts[1].ifEmpty { null },
            countryCode = parts[2],
            coordinates = GeoCoordinates(parts[3].toDouble(), parts[4].toDouble()),
            zoneId = ZoneId.of(parts[5]),
            population = parts[6].toLong(),
        )
    }

    private companion object {
        val RAW: List<String> get() = WORLD + INDIA_TOWNS

        /**
         * District headquarters and smaller Indian towns.
         *
         * Kept as a separate block because coverage here matters more than anywhere else:
         * most people are not born in a metro, and a birth place that cannot be found makes
         * the whole app unusable. All of India shares Asia/Kolkata, so the timezone is
         * uniform and only the coordinates vary.
         */
        val INDIA_TOWNS = listOf(
            // Uttarakhand
            "Bageshwar|Uttarakhand|IN|29.8373|79.7710|Asia/Kolkata|9079",
            "Almora|Uttarakhand|IN|29.5892|79.6467|Asia/Kolkata|35513",
            "Pithoragarh|Uttarakhand|IN|29.5829|80.2182|Asia/Kolkata|56044",
            "Champawat|Uttarakhand|IN|29.3360|80.0910|Asia/Kolkata|5900",
            "Nainital|Uttarakhand|IN|29.3803|79.4636|Asia/Kolkata|41377",
            "Haldwani|Uttarakhand|IN|29.2183|79.5130|Asia/Kolkata|156078",
            "Rudrapur|Uttarakhand|IN|28.9845|79.4141|Asia/Kolkata|154554",
            "Kashipur|Uttarakhand|IN|29.2104|78.9619|Asia/Kolkata|121623",
            "Rishikesh|Uttarakhand|IN|30.0869|78.2676|Asia/Kolkata|102138",
            "Roorkee|Uttarakhand|IN|29.8543|77.8880|Asia/Kolkata|118200",
            "Kotdwar|Uttarakhand|IN|29.7455|78.5223|Asia/Kolkata|33035",
            "Mussoorie|Uttarakhand|IN|30.4598|78.0644|Asia/Kolkata|30118",
            "Ranikhet|Uttarakhand|IN|29.6434|79.4322|Asia/Kolkata|18886",
            "Pauri|Uttarakhand|IN|30.1500|78.7800|Asia/Kolkata|25440",
            "Gopeshwar|Uttarakhand|IN|30.4088|79.3167|Asia/Kolkata|21447",
            "Chamoli|Uttarakhand|IN|30.4000|79.3200|Asia/Kolkata|21447",
            "Joshimath|Uttarakhand|IN|30.5550|79.5645|Asia/Kolkata|16709",
            "Rudraprayag|Uttarakhand|IN|30.2844|78.9811|Asia/Kolkata|9313",
            "Uttarkashi|Uttarakhand|IN|30.7268|78.4354|Asia/Kolkata|17475",
            "New Tehri|Uttarakhand|IN|30.3778|78.4803|Asia/Kolkata|24014",
            "Srinagar Garhwal|Uttarakhand|IN|30.2230|78.7830|Asia/Kolkata|20115",
            "Karnaprayag|Uttarakhand|IN|30.2560|79.2160|Asia/Kolkata|7000",
            "Tanakpur|Uttarakhand|IN|29.0730|80.1080|Asia/Kolkata|18000",
            "Khatima|Uttarakhand|IN|28.9210|79.9700|Asia/Kolkata|22000",
            "Sitarganj|Uttarakhand|IN|28.9290|79.7050|Asia/Kolkata|30000",
            "Jaspur|Uttarakhand|IN|29.2800|78.8200|Asia/Kolkata|50000",
            "Dwarahat|Uttarakhand|IN|29.7770|79.4340|Asia/Kolkata|5000",
            "Lohaghat|Uttarakhand|IN|29.4030|80.0890|Asia/Kolkata|6000",
            "Dharchula|Uttarakhand|IN|29.8480|80.5310|Asia/Kolkata|7000",
            "Munsiyari|Uttarakhand|IN|30.0670|80.2380|Asia/Kolkata|4000",
            "Berinag|Uttarakhand|IN|29.7830|80.0500|Asia/Kolkata|4000",
            "Kapkot|Uttarakhand|IN|29.9370|79.9000|Asia/Kolkata|3000",
            "Badrinath|Uttarakhand|IN|30.7433|79.4938|Asia/Kolkata|2438",
            "Kedarnath|Uttarakhand|IN|30.7346|79.0669|Asia/Kolkata|612",
            "Nanakmatta|Uttarakhand|IN|28.9950|79.7500|Asia/Kolkata|12000",
            "Bhowali|Uttarakhand|IN|29.3900|79.5040|Asia/Kolkata|5000",
            "Kaladhungi|Uttarakhand|IN|29.2760|79.3320|Asia/Kolkata|6000",
            "Ramnagar|Uttarakhand|IN|29.3940|79.1250|Asia/Kolkata|53000",
            "Vikasnagar|Uttarakhand|IN|30.4670|77.7730|Asia/Kolkata|25000",
            "Doiwala|Uttarakhand|IN|30.1770|78.1200|Asia/Kolkata|20000",

            // Himachal Pradesh
            "Manali|Himachal Pradesh|IN|32.2432|77.1892|Asia/Kolkata|8096",
            "Dharamshala|Himachal Pradesh|IN|32.2190|76.3234|Asia/Kolkata|30764",
            "Kullu|Himachal Pradesh|IN|31.9578|77.1092|Asia/Kolkata|18536",
            "Mandi|Himachal Pradesh|IN|31.7080|76.9318|Asia/Kolkata|26422",
            "Solan|Himachal Pradesh|IN|30.9045|77.0967|Asia/Kolkata|39256",
            "Bilaspur HP|Himachal Pradesh|IN|31.3300|76.7600|Asia/Kolkata|13654",
            "Chamba|Himachal Pradesh|IN|32.5560|76.1260|Asia/Kolkata|20312",
            "Una|Himachal Pradesh|IN|31.4685|76.2708|Asia/Kolkata|20000",
            "Hamirpur HP|Himachal Pradesh|IN|31.6840|76.5220|Asia/Kolkata|17000",
            "Palampur|Himachal Pradesh|IN|32.1140|76.5360|Asia/Kolkata|40385",
            "Kangra|Himachal Pradesh|IN|32.0998|76.2691|Asia/Kolkata|9500",
            "Keylong|Himachal Pradesh|IN|32.5710|77.0290|Asia/Kolkata|1200",
            "Reckong Peo|Himachal Pradesh|IN|31.5400|78.2700|Asia/Kolkata|3000",

            // Uttar Pradesh
            "Ayodhya|Uttar Pradesh|IN|26.7922|82.1998|Asia/Kolkata|55890",
            "Rae Bareli|Uttar Pradesh|IN|26.2320|81.2330|Asia/Kolkata|191316",
            "Sultanpur|Uttar Pradesh|IN|26.2650|82.0730|Asia/Kolkata|107640",
            "Jaunpur|Uttar Pradesh|IN|25.7460|82.6840|Asia/Kolkata|180362",
            "Azamgarh|Uttar Pradesh|IN|26.0680|83.1840|Asia/Kolkata|110983",
            "Ballia|Uttar Pradesh|IN|25.7580|84.1490|Asia/Kolkata|104424",
            "Deoria|Uttar Pradesh|IN|26.5020|83.7790|Asia/Kolkata|122431",
            "Basti|Uttar Pradesh|IN|26.7920|82.7300|Asia/Kolkata|114657",
            "Mirzapur|Uttar Pradesh|IN|25.1460|82.5690|Asia/Kolkata|233691",
            "Etawah|Uttar Pradesh|IN|26.7855|79.0150|Asia/Kolkata|256838",
            "Mainpuri|Uttar Pradesh|IN|27.2350|79.0270|Asia/Kolkata|128000",
            "Shahjahanpur|Uttar Pradesh|IN|27.8830|79.9100|Asia/Kolkata|346103",
            "Rampur|Uttar Pradesh|IN|28.8150|79.0250|Asia/Kolkata|325313",
            "Muzaffarnagar|Uttar Pradesh|IN|29.4700|77.7000|Asia/Kolkata|392768",
            "Bijnor|Uttar Pradesh|IN|29.3730|78.1360|Asia/Kolkata|93297",
            "Hapur|Uttar Pradesh|IN|28.7300|77.7800|Asia/Kolkata|262983",
            "Bulandshahr|Uttar Pradesh|IN|28.4070|77.8500|Asia/Kolkata|235310",
            "Etah|Uttar Pradesh|IN|27.5580|78.6620|Asia/Kolkata|118000",
            "Farrukhabad|Uttar Pradesh|IN|27.3900|79.5800|Asia/Kolkata|276581",
            "Banda|Uttar Pradesh|IN|25.4760|80.3350|Asia/Kolkata|160000",
            "Fatehpur|Uttar Pradesh|IN|25.9300|80.8000|Asia/Kolkata|193310",
            "Unnao|Uttar Pradesh|IN|26.5460|80.4870|Asia/Kolkata|177000",
            "Hardoi|Uttar Pradesh|IN|27.4180|80.1310|Asia/Kolkata|197000",
            "Sitapur|Uttar Pradesh|IN|27.5680|80.6820|Asia/Kolkata|177000",
            "Lakhimpur|Uttar Pradesh|IN|27.9480|80.7790|Asia/Kolkata|150000",
            "Bahraich|Uttar Pradesh|IN|27.5740|81.5940|Asia/Kolkata|186000",
            "Gonda|Uttar Pradesh|IN|27.1330|81.9600|Asia/Kolkata|130000",
            "Pratapgarh UP|Uttar Pradesh|IN|25.8970|81.9440|Asia/Kolkata|80000",
            "Chandauli|Uttar Pradesh|IN|25.2600|83.2680|Asia/Kolkata|30000",
            "Ghazipur|Uttar Pradesh|IN|25.5880|83.5780|Asia/Kolkata|121020",
            "Vrindavan|Uttar Pradesh|IN|27.5800|77.7000|Asia/Kolkata|63005",
            "Orai|Uttar Pradesh|IN|25.9900|79.4500|Asia/Kolkata|190000",
            "Budaun|Uttar Pradesh|IN|28.0400|79.1200|Asia/Kolkata|161555",
            "Pilibhit|Uttar Pradesh|IN|28.6400|79.8000|Asia/Kolkata|130000",
            "Amroha|Uttar Pradesh|IN|28.9000|78.4700|Asia/Kolkata|198471",
            "Sambhal|Uttar Pradesh|IN|28.5800|78.5700|Asia/Kolkata|220813",
            "Kannauj|Uttar Pradesh|IN|27.0500|79.9200|Asia/Kolkata|84862",
            "Barabanki|Uttar Pradesh|IN|26.9300|81.2000|Asia/Kolkata|146000",

            // Bihar and Jharkhand
            "Darbhanga|Bihar|IN|26.1520|85.8970|Asia/Kolkata|294116",
            "Purnia|Bihar|IN|25.7770|87.4750|Asia/Kolkata|282248",
            "Ara|Bihar|IN|25.5560|84.6630|Asia/Kolkata|261430",
            "Begusarai|Bihar|IN|25.4180|86.1300|Asia/Kolkata|252008",
            "Katihar|Bihar|IN|25.5400|87.5800|Asia/Kolkata|240838",
            "Munger|Bihar|IN|25.3800|86.4700|Asia/Kolkata|213101",
            "Chapra|Bihar|IN|25.7800|84.7300|Asia/Kolkata|202352",
            "Saharsa|Bihar|IN|25.8800|86.6000|Asia/Kolkata|156540",
            "Sasaram|Bihar|IN|24.9500|84.0300|Asia/Kolkata|147396",
            "Hajipur|Bihar|IN|25.6900|85.2100|Asia/Kolkata|147688",
            "Motihari|Bihar|IN|26.6500|84.9200|Asia/Kolkata|126158",
            "Nalanda|Bihar|IN|25.1300|85.4400|Asia/Kolkata|100000",
            "Bodh Gaya|Bihar|IN|24.6960|84.9920|Asia/Kolkata|45000",
            "Bokaro|Jharkhand|IN|23.6690|86.1510|Asia/Kolkata|563417",
            "Deoghar|Jharkhand|IN|24.4800|86.7000|Asia/Kolkata|203116",
            "Hazaribagh|Jharkhand|IN|23.9900|85.3600|Asia/Kolkata|153599",
            "Giridih|Jharkhand|IN|24.1800|86.3000|Asia/Kolkata|143529",
            "Ramgarh|Jharkhand|IN|23.6300|85.5200|Asia/Kolkata|88943",

            // Rajasthan
            "Alwar|Rajasthan|IN|27.5530|76.6350|Asia/Kolkata|341422",
            "Bharatpur|Rajasthan|IN|27.2170|77.4900|Asia/Kolkata|252838",
            "Sikar|Rajasthan|IN|27.6100|75.1400|Asia/Kolkata|237579",
            "Pali|Rajasthan|IN|25.7700|73.3300|Asia/Kolkata|229956",
            "Sri Ganganagar|Rajasthan|IN|29.9200|73.8800|Asia/Kolkata|224773",
            "Bhilwara|Rajasthan|IN|25.3500|74.6300|Asia/Kolkata|360009",
            "Chittorgarh|Rajasthan|IN|24.8790|74.6290|Asia/Kolkata|116406",
            "Jhunjhunu|Rajasthan|IN|28.1300|75.4000|Asia/Kolkata|118966",
            "Nagaur|Rajasthan|IN|27.2000|73.7300|Asia/Kolkata|102872",
            "Banswara|Rajasthan|IN|23.5500|74.4500|Asia/Kolkata|101017",
            "Mount Abu|Rajasthan|IN|24.5925|72.7156|Asia/Kolkata|22943",
            "Pushkar|Rajasthan|IN|26.4900|74.5500|Asia/Kolkata|21626",
            "Jaisalmer|Rajasthan|IN|26.9157|70.9083|Asia/Kolkata|65471",
            "Barmer|Rajasthan|IN|25.7500|71.3800|Asia/Kolkata|100000",
            "Hanumangarh|Rajasthan|IN|29.5800|74.3200|Asia/Kolkata|151144",

            // Madhya Pradesh and Chhattisgarh
            "Rewa|Madhya Pradesh|IN|24.5300|81.3000|Asia/Kolkata|235654",
            "Dewas|Madhya Pradesh|IN|22.9600|76.0500|Asia/Kolkata|289550",
            "Khandwa|Madhya Pradesh|IN|21.8300|76.3500|Asia/Kolkata|200738",
            "Burhanpur|Madhya Pradesh|IN|21.3000|76.2300|Asia/Kolkata|210891",
            "Chhindwara|Madhya Pradesh|IN|22.0600|78.9400|Asia/Kolkata|150000",
            "Vidisha|Madhya Pradesh|IN|23.5200|77.8100|Asia/Kolkata|155951",
            "Shivpuri|Madhya Pradesh|IN|25.4200|77.6600|Asia/Kolkata|179977",
            "Khajuraho|Madhya Pradesh|IN|24.8500|79.9300|Asia/Kolkata|24481",
            "Bilaspur|Chhattisgarh|IN|22.0800|82.1500|Asia/Kolkata|331030",
            "Korba|Chhattisgarh|IN|22.3500|82.6800|Asia/Kolkata|365253",
            "Durg|Chhattisgarh|IN|21.1900|81.2800|Asia/Kolkata|268679",
            "Jagdalpur|Chhattisgarh|IN|19.0800|82.0300|Asia/Kolkata|125463",

            // Maharashtra and Goa
            "Solapur|Maharashtra|IN|17.6600|75.9060|Asia/Kolkata|951558",
            "Jalgaon|Maharashtra|IN|21.0100|75.5600|Asia/Kolkata|460468",
            "Akola|Maharashtra|IN|20.7000|77.0000|Asia/Kolkata|537489",
            "Latur|Maharashtra|IN|18.4000|76.5800|Asia/Kolkata|382754",
            "Ahmednagar|Maharashtra|IN|19.0900|74.7400|Asia/Kolkata|350905",
            "Chandrapur|Maharashtra|IN|19.9500|79.3000|Asia/Kolkata|320379",
            "Parbhani|Maharashtra|IN|19.2700|76.7700|Asia/Kolkata|307191",
            "Satara|Maharashtra|IN|17.6900|74.0000|Asia/Kolkata|120079",
            "Ratnagiri|Maharashtra|IN|16.9900|73.3000|Asia/Kolkata|76229",
            "Beed|Maharashtra|IN|18.9900|75.7600|Asia/Kolkata|146237",
            "Shirdi|Maharashtra|IN|19.7660|74.4770|Asia/Kolkata|36000",
            "Navi Mumbai|Maharashtra|IN|19.0330|73.0297|Asia/Kolkata|1119477",
            "Kalyan|Maharashtra|IN|19.2437|73.1355|Asia/Kolkata|1246381",
            "Vasai|Maharashtra|IN|19.3910|72.8300|Asia/Kolkata|1221233",
            "Margao|Goa|IN|15.2832|73.9862|Asia/Kolkata|87650",
            "Vasco da Gama|Goa|IN|15.3980|73.8110|Asia/Kolkata|100000",
            "Mapusa|Goa|IN|15.5910|73.8090|Asia/Kolkata|40487",

            // Gujarat
            "Gandhinagar|Gujarat|IN|23.2156|72.6369|Asia/Kolkata|292797",
            "Junagadh|Gujarat|IN|21.5200|70.4600|Asia/Kolkata|319462",
            "Anand|Gujarat|IN|22.5600|72.9600|Asia/Kolkata|209410",
            "Nadiad|Gujarat|IN|22.6900|72.8600|Asia/Kolkata|225071",
            "Bharuch|Gujarat|IN|21.7000|72.9900|Asia/Kolkata|168000",
            "Navsari|Gujarat|IN|20.9500|72.9300|Asia/Kolkata|171109",
            "Porbandar|Gujarat|IN|21.6400|69.6100|Asia/Kolkata|152760",
            "Bhuj|Gujarat|IN|23.2500|69.6700|Asia/Kolkata|188238",
            "Dwarka|Gujarat|IN|22.2400|68.9700|Asia/Kolkata|38873",
            "Somnath|Gujarat|IN|20.8880|70.4010|Asia/Kolkata|20000",

            // South India
            "Tirunelveli|Tamil Nadu|IN|8.7139|77.7567|Asia/Kolkata|474838",
            "Erode|Tamil Nadu|IN|11.3410|77.7170|Asia/Kolkata|498121",
            "Vellore|Tamil Nadu|IN|12.9165|79.1325|Asia/Kolkata|423425",
            "Thoothukudi|Tamil Nadu|IN|8.7642|78.1348|Asia/Kolkata|237830",
            "Thanjavur|Tamil Nadu|IN|10.7870|79.1378|Asia/Kolkata|222943",
            "Dindigul|Tamil Nadu|IN|10.3620|77.9800|Asia/Kolkata|207225",
            "Kanchipuram|Tamil Nadu|IN|12.8340|79.7040|Asia/Kolkata|164384",
            "Cuddalore|Tamil Nadu|IN|11.7480|79.7710|Asia/Kolkata|173636",
            "Nagercoil|Tamil Nadu|IN|8.1780|77.4290|Asia/Kolkata|224329",
            "Rameswaram|Tamil Nadu|IN|9.2880|79.3130|Asia/Kolkata|44856",
            "Ooty|Tamil Nadu|IN|11.4102|76.6950|Asia/Kolkata|88430",
            "Kumbakonam|Tamil Nadu|IN|10.9600|79.3800|Asia/Kolkata|140156",
            "Alappuzha|Kerala|IN|9.4981|76.3388|Asia/Kolkata|174164",
            "Kannur|Kerala|IN|11.8745|75.3704|Asia/Kolkata|232486",
            "Palakkad|Kerala|IN|10.7867|76.6548|Asia/Kolkata|130955",
            "Kottayam|Kerala|IN|9.5916|76.5222|Asia/Kolkata|136812",
            "Malappuram|Kerala|IN|11.0400|76.0800|Asia/Kolkata|101386",
            "Guruvayur|Kerala|IN|10.5946|76.0410|Asia/Kolkata|21187",
            "Davangere|Karnataka|IN|14.4644|75.9218|Asia/Kolkata|435125",
            "Ballari|Karnataka|IN|15.1394|76.9214|Asia/Kolkata|409644",
            "Shivamogga|Karnataka|IN|13.9299|75.5681|Asia/Kolkata|322650",
            "Tumakuru|Karnataka|IN|13.3392|77.1010|Asia/Kolkata|305821",
            "Udupi|Karnataka|IN|13.3409|74.7421|Asia/Kolkata|165401",
            "Hampi|Karnataka|IN|15.3350|76.4600|Asia/Kolkata|3000",
            "Nellore|Andhra Pradesh|IN|14.4426|79.9865|Asia/Kolkata|558548",
            "Kurnool|Andhra Pradesh|IN|15.8281|78.0373|Asia/Kolkata|484327",
            "Rajahmundry|Andhra Pradesh|IN|17.0005|81.8040|Asia/Kolkata|341831",
            "Kakinada|Andhra Pradesh|IN|16.9891|82.2475|Asia/Kolkata|443028",
            "Anantapur|Andhra Pradesh|IN|14.6819|77.6006|Asia/Kolkata|340613",
            "Kadapa|Andhra Pradesh|IN|14.4674|78.8241|Asia/Kolkata|344893",
            "Nizamabad|Telangana|IN|18.6725|78.0941|Asia/Kolkata|311152",
            "Karimnagar|Telangana|IN|18.4386|79.1288|Asia/Kolkata|297447",
            "Khammam|Telangana|IN|17.2473|80.1514|Asia/Kolkata|262255",

            // East and North East
            "Kharagpur|West Bengal|IN|22.3460|87.2320|Asia/Kolkata|207604",
            "Malda|West Bengal|IN|25.0000|88.1400|Asia/Kolkata|216083",
            "Bardhaman|West Bengal|IN|23.2500|87.8500|Asia/Kolkata|314265",
            "Darjeeling|West Bengal|IN|27.0410|88.2663|Asia/Kolkata|118805",
            "Kalyani|West Bengal|IN|22.9750|88.4344|Asia/Kolkata|100575",
            "Berhampore|West Bengal|IN|24.1000|88.2500|Asia/Kolkata|195223",
            "Haldia|West Bengal|IN|22.0600|88.1100|Asia/Kolkata|200827",
            "Sambalpur|Odisha|IN|21.4700|83.9700|Asia/Kolkata|335761",
            "Berhampur|Odisha|IN|19.3150|84.7940|Asia/Kolkata|355823",
            "Puri|Odisha|IN|19.8135|85.8312|Asia/Kolkata|200564",
            "Balasore|Odisha|IN|21.5000|86.9300|Asia/Kolkata|144373",
            "Silchar|Assam|IN|24.8333|92.7789|Asia/Kolkata|228951",
            "Dibrugarh|Assam|IN|27.4728|94.9120|Asia/Kolkata|154019",
            "Jorhat|Assam|IN|26.7509|94.2037|Asia/Kolkata|153889",
            "Tezpur|Assam|IN|26.6338|92.8000|Asia/Kolkata|100000",
            "Nagaon|Assam|IN|26.3500|92.6800|Asia/Kolkata|147231",

            // Punjab, Haryana, Kashmir
            "Bathinda|Punjab|IN|30.2110|74.9455|Asia/Kolkata|285813",
            "Mohali|Punjab|IN|30.7046|76.7179|Asia/Kolkata|176152",
            "Pathankot|Punjab|IN|32.2643|75.6421|Asia/Kolkata|159909",
            "Hoshiarpur|Punjab|IN|31.5320|75.9110|Asia/Kolkata|168653",
            "Moga|Punjab|IN|30.8000|75.1700|Asia/Kolkata|159897",
            "Firozpur|Punjab|IN|30.9250|74.6130|Asia/Kolkata|110091",
            "Ambala|Haryana|IN|30.3782|76.7767|Asia/Kolkata|207934",
            "Yamunanagar|Haryana|IN|30.1290|77.2674|Asia/Kolkata|216000",
            "Sonipat|Haryana|IN|28.9931|77.0151|Asia/Kolkata|289333",
            "Sirsa|Haryana|IN|29.5350|75.0280|Asia/Kolkata|182534",
            "Bhiwani|Haryana|IN|28.7930|76.1390|Asia/Kolkata|197662",
            "Rewari|Haryana|IN|28.1990|76.6170|Asia/Kolkata|143021",
            "Kurukshetra|Haryana|IN|29.9695|76.8783|Asia/Kolkata|150000",
            "Anantnag|Jammu and Kashmir|IN|33.7311|75.1487|Asia/Kolkata|108505",
            "Baramulla|Jammu and Kashmir|IN|34.2090|74.3430|Asia/Kolkata|71434",
            "Udhampur|Jammu and Kashmir|IN|32.9160|75.1420|Asia/Kolkata|103500",
            "Leh|Ladakh|IN|34.1526|77.5771|Asia/Kolkata|30870",
            "Kargil|Ladakh|IN|34.5539|76.1349|Asia/Kolkata|16338",
        )

        // name|admin|country|lat|lon|IANA zone|population
        val WORLD = listOf(
            // --- India ---
            "Mumbai|Maharashtra|IN|19.0760|72.8777|Asia/Kolkata|20411000",
            "Delhi|Delhi|IN|28.6139|77.2090|Asia/Kolkata|16787941",
            "New Delhi|Delhi|IN|28.6139|77.2090|Asia/Kolkata|16787941",
            "Bengaluru|Karnataka|IN|12.9716|77.5946|Asia/Kolkata|12764935",
            "Bangalore|Karnataka|IN|12.9716|77.5946|Asia/Kolkata|12764935",
            "Hyderabad|Telangana|IN|17.3850|78.4867|Asia/Kolkata|10004144",
            "Ahmedabad|Gujarat|IN|23.0225|72.5714|Asia/Kolkata|8450000",
            "Chennai|Tamil Nadu|IN|13.0827|80.2707|Asia/Kolkata|11324000",
            "Kolkata|West Bengal|IN|22.5726|88.3639|Asia/Kolkata|14850000",
            "Surat|Gujarat|IN|21.1702|72.8311|Asia/Kolkata|6936534",
            "Pune|Maharashtra|IN|18.5204|73.8567|Asia/Kolkata|6629347",
            "Jaipur|Rajasthan|IN|26.9124|75.7873|Asia/Kolkata|3945000",
            "Lucknow|Uttar Pradesh|IN|26.8467|80.9462|Asia/Kolkata|3382000",
            "Kanpur|Uttar Pradesh|IN|26.4499|80.3319|Asia/Kolkata|3067663",
            "Nagpur|Maharashtra|IN|21.1458|79.0882|Asia/Kolkata|2893000",
            "Indore|Madhya Pradesh|IN|22.7196|75.8577|Asia/Kolkata|2170295",
            "Thane|Maharashtra|IN|19.2183|72.9781|Asia/Kolkata|1841000",
            "Bhopal|Madhya Pradesh|IN|23.2599|77.4126|Asia/Kolkata|1883381",
            "Visakhapatnam|Andhra Pradesh|IN|17.6868|83.2185|Asia/Kolkata|2035922",
            "Patna|Bihar|IN|25.5941|85.1376|Asia/Kolkata|2046652",
            "Vadodara|Gujarat|IN|22.3072|73.1812|Asia/Kolkata|1670806",
            "Ghaziabad|Uttar Pradesh|IN|28.6692|77.4538|Asia/Kolkata|1636068",
            "Ludhiana|Punjab|IN|30.9010|75.8573|Asia/Kolkata|1618879",
            "Agra|Uttar Pradesh|IN|27.1767|78.0081|Asia/Kolkata|1585704",
            "Nashik|Maharashtra|IN|19.9975|73.7898|Asia/Kolkata|1486053",
            "Faridabad|Haryana|IN|28.4089|77.3178|Asia/Kolkata|1414050",
            "Meerut|Uttar Pradesh|IN|28.9845|77.7064|Asia/Kolkata|1305429",
            "Rajkot|Gujarat|IN|22.3039|70.8022|Asia/Kolkata|1286995",
            "Varanasi|Uttar Pradesh|IN|25.3176|82.9739|Asia/Kolkata|1198491",
            "Srinagar|Jammu and Kashmir|IN|34.0837|74.7973|Asia/Kolkata|1180570",
            "Aurangabad|Maharashtra|IN|19.8762|75.3433|Asia/Kolkata|1175116",
            "Dhanbad|Jharkhand|IN|23.7957|86.4304|Asia/Kolkata|1162472",
            "Amritsar|Punjab|IN|31.6340|74.8723|Asia/Kolkata|1132761",
            "Allahabad|Uttar Pradesh|IN|25.4358|81.8463|Asia/Kolkata|1112544",
            "Prayagraj|Uttar Pradesh|IN|25.4358|81.8463|Asia/Kolkata|1112544",
            "Ranchi|Jharkhand|IN|23.3441|85.3096|Asia/Kolkata|1073440",
            "Howrah|West Bengal|IN|22.5958|88.2636|Asia/Kolkata|1072161",
            "Coimbatore|Tamil Nadu|IN|11.0168|76.9558|Asia/Kolkata|1061447",
            "Jabalpur|Madhya Pradesh|IN|23.1815|79.9864|Asia/Kolkata|1055525",
            "Gwalior|Madhya Pradesh|IN|26.2183|78.1828|Asia/Kolkata|1054420",
            "Vijayawada|Andhra Pradesh|IN|16.5062|80.6480|Asia/Kolkata|1034358",
            "Jodhpur|Rajasthan|IN|26.2389|73.0243|Asia/Kolkata|1033756",
            "Madurai|Tamil Nadu|IN|9.9252|78.1198|Asia/Kolkata|1017865",
            "Raipur|Chhattisgarh|IN|21.2514|81.6296|Asia/Kolkata|1010087",
            "Kota|Rajasthan|IN|25.2138|75.8648|Asia/Kolkata|1001365",
            "Chandigarh|Chandigarh|IN|30.7333|76.7794|Asia/Kolkata|1055450",
            "Guwahati|Assam|IN|26.1445|91.7362|Asia/Kolkata|963429",
            "Mysuru|Karnataka|IN|12.2958|76.6394|Asia/Kolkata|920550",
            "Mysore|Karnataka|IN|12.2958|76.6394|Asia/Kolkata|920550",
            "Thiruvananthapuram|Kerala|IN|8.5241|76.9366|Asia/Kolkata|957730",
            "Kochi|Kerala|IN|9.9312|76.2673|Asia/Kolkata|677381",
            "Bhubaneswar|Odisha|IN|20.2961|85.8245|Asia/Kolkata|837737",
            "Dehradun|Uttarakhand|IN|30.3165|78.0322|Asia/Kolkata|578420",
            "Noida|Uttar Pradesh|IN|28.5355|77.3910|Asia/Kolkata|642381",
            "Gurugram|Haryana|IN|28.4595|77.0266|Asia/Kolkata|876969",
            "Jamshedpur|Jharkhand|IN|22.8046|86.2029|Asia/Kolkata|629659",
            "Udaipur|Rajasthan|IN|24.5854|73.7125|Asia/Kolkata|451735",
            "Shimla|Himachal Pradesh|IN|31.1048|77.1734|Asia/Kolkata|169578",
            "Panaji|Goa|IN|15.4909|73.8278|Asia/Kolkata|114405",
            "Puducherry|Puducherry|IN|11.9416|79.8083|Asia/Kolkata|244377",
            "Tirupati|Andhra Pradesh|IN|13.6288|79.4192|Asia/Kolkata|374260",
            "Haridwar|Uttarakhand|IN|29.9457|78.1642|Asia/Kolkata|228832",
            "Ujjain|Madhya Pradesh|IN|23.1793|75.7849|Asia/Kolkata|515215",
            "Ajmer|Rajasthan|IN|26.4499|74.6399|Asia/Kolkata|542321",
            "Siliguri|West Bengal|IN|26.7271|88.3953|Asia/Kolkata|513264",
            "Jammu|Jammu and Kashmir|IN|32.7266|74.8570|Asia/Kolkata|502197",
            "Mangaluru|Karnataka|IN|12.9141|74.8560|Asia/Kolkata|623841",
            "Hubballi|Karnataka|IN|15.3647|75.1240|Asia/Kolkata|943857",
            "Salem|Tamil Nadu|IN|11.6643|78.1460|Asia/Kolkata|917414",
            "Tiruchirappalli|Tamil Nadu|IN|10.7905|78.7047|Asia/Kolkata|916857",
            "Bareilly|Uttar Pradesh|IN|28.3670|79.4304|Asia/Kolkata|903668",
            "Aligarh|Uttar Pradesh|IN|27.8974|78.0880|Asia/Kolkata|874408",
            "Moradabad|Uttar Pradesh|IN|28.8386|78.7733|Asia/Kolkata|887871",
            "Gorakhpur|Uttar Pradesh|IN|26.7606|83.3732|Asia/Kolkata|673446",
            "Guntur|Andhra Pradesh|IN|16.3067|80.4365|Asia/Kolkata|743354",
            "Warangal|Telangana|IN|17.9689|79.5941|Asia/Kolkata|811844",
            "Cuttack|Odisha|IN|20.4625|85.8830|Asia/Kolkata|606007",
            "Kolhapur|Maharashtra|IN|16.7050|74.2433|Asia/Kolkata|561837",
            "Nanded|Maharashtra|IN|19.1383|77.3210|Asia/Kolkata|550564",
            "Sangli|Maharashtra|IN|16.8524|74.5815|Asia/Kolkata|502697",
            "Bhavnagar|Gujarat|IN|21.7645|72.1519|Asia/Kolkata|605882",
            "Jamnagar|Gujarat|IN|22.4707|70.0577|Asia/Kolkata|600943",
            "Bikaner|Rajasthan|IN|28.0229|73.3119|Asia/Kolkata|644406",
            "Amravati|Maharashtra|IN|20.9320|77.7523|Asia/Kolkata|647057",
            "Bhilai|Chhattisgarh|IN|21.2094|81.4285|Asia/Kolkata|625697",
            "Asansol|West Bengal|IN|23.6839|86.9523|Asia/Kolkata|563917",
            "Durgapur|West Bengal|IN|23.5204|87.3119|Asia/Kolkata|566937",
            "Ambattur|Tamil Nadu|IN|13.1143|80.1548|Asia/Kolkata|466205",
            "Belagavi|Karnataka|IN|15.8497|74.4977|Asia/Kolkata|610350",
            "Kozhikode|Kerala|IN|11.2588|75.7804|Asia/Kolkata|550440",
            "Thrissur|Kerala|IN|10.5276|76.2144|Asia/Kolkata|315596",
            "Kollam|Kerala|IN|8.8932|76.6141|Asia/Kolkata|397419",
            "Muzaffarpur|Bihar|IN|26.1209|85.3647|Asia/Kolkata|393724",
            "Gaya|Bihar|IN|24.7914|84.9994|Asia/Kolkata|470839",
            "Bhagalpur|Bihar|IN|25.2425|86.9842|Asia/Kolkata|410210",
            "Rourkela|Odisha|IN|22.2604|84.8536|Asia/Kolkata|483418",
            "Jalandhar|Punjab|IN|31.3260|75.5762|Asia/Kolkata|873725",
            "Patiala|Punjab|IN|30.3398|76.3869|Asia/Kolkata|446246",
            "Rohtak|Haryana|IN|28.8955|76.6066|Asia/Kolkata|374292",
            "Hisar|Haryana|IN|29.1492|75.7217|Asia/Kolkata|301249",
            "Karnal|Haryana|IN|29.6857|76.9905|Asia/Kolkata|286827",
            "Panipat|Haryana|IN|29.3909|76.9635|Asia/Kolkata|294292",
            "Saharanpur|Uttar Pradesh|IN|29.9680|77.5552|Asia/Kolkata|703345",
            "Mathura|Uttar Pradesh|IN|27.4924|77.6737|Asia/Kolkata|349909",
            "Firozabad|Uttar Pradesh|IN|27.1592|78.3957|Asia/Kolkata|603797",
            "Jhansi|Uttar Pradesh|IN|25.4484|78.5685|Asia/Kolkata|507293",
            "Ratlam|Madhya Pradesh|IN|23.3315|75.0367|Asia/Kolkata|264914",
            "Sagar|Madhya Pradesh|IN|23.8388|78.7378|Asia/Kolkata|370296",
            "Satna|Madhya Pradesh|IN|24.6005|80.8322|Asia/Kolkata|283004",
            "Imphal|Manipur|IN|24.8170|93.9368|Asia/Kolkata|268243",
            "Shillong|Meghalaya|IN|25.5788|91.8933|Asia/Kolkata|143229",
            "Agartala|Tripura|IN|23.8315|91.2868|Asia/Kolkata|400004",
            "Aizawl|Mizoram|IN|23.7271|92.7176|Asia/Kolkata|293416",
            "Itanagar|Arunachal Pradesh|IN|27.0844|93.6053|Asia/Kolkata|59490",
            "Kohima|Nagaland|IN|25.6751|94.1086|Asia/Kolkata|99039",
            "Gangtok|Sikkim|IN|27.3389|88.6065|Asia/Kolkata|100286",
            "Dispur|Assam|IN|26.1433|91.7898|Asia/Kolkata|963429",
            "Port Blair|Andaman and Nicobar|IN|11.6234|92.7265|Asia/Kolkata|100608",

            // --- South Asia ---
            "Karachi||PK|24.8607|67.0011|Asia/Karachi|14910352",
            "Lahore||PK|31.5204|74.3587|Asia/Karachi|11126285",
            "Islamabad||PK|33.6844|73.0479|Asia/Karachi|1014825",
            "Dhaka||BD|23.8103|90.4125|Asia/Dhaka|8906039",
            "Chittagong||BD|22.3569|91.7832|Asia/Dhaka|2592439",
            "Kathmandu||NP|27.7172|85.3240|Asia/Kathmandu|1442271",
            "Colombo||LK|6.9271|79.8612|Asia/Colombo|752993",
            "Kabul||AF|34.5553|69.2075|Asia/Kabul|4434550",
            "Thimphu||BT|27.4728|89.6390|Asia/Thimphu|114551",
            "Male||MV|4.1755|73.5093|Indian/Maldives|133412",

            // --- Middle East ---
            "Dubai||AE|25.2048|55.2708|Asia/Dubai|3331420",
            "Abu Dhabi||AE|24.4539|54.3773|Asia/Dubai|1482816",
            "Doha||QA|25.2854|51.5310|Asia/Qatar|1186023",
            "Riyadh||SA|24.7136|46.6753|Asia/Riyadh|7676654",
            "Jeddah||SA|21.4858|39.1925|Asia/Riyadh|4697000",
            "Kuwait City||KW|29.3759|47.9774|Asia/Kuwait|2989000",
            "Muscat||OM|23.5880|58.3829|Asia/Muscat|1421409",
            "Manama||BH|26.2285|50.5860|Asia/Bahrain|157474",
            "Tehran||IR|35.6892|51.3890|Asia/Tehran|8693706",
            "Baghdad||IQ|33.3152|44.3661|Asia/Baghdad|7511920",
            "Istanbul||TR|41.0082|28.9784|Europe/Istanbul|15462452",
            "Ankara||TR|39.9334|32.8597|Europe/Istanbul|5663322",
            "Tel Aviv||IL|32.0853|34.7818|Asia/Jerusalem|451523",
            "Jerusalem||IL|31.7683|35.2137|Asia/Jerusalem|936425",

            // --- East and Southeast Asia ---
            "Singapore||SG|1.3521|103.8198|Asia/Singapore|5453600",
            "Kuala Lumpur||MY|3.1390|101.6869|Asia/Kuala_Lumpur|1808000",
            "Bangkok||TH|13.7563|100.5018|Asia/Bangkok|10539000",
            "Jakarta||ID|-6.2088|106.8456|Asia/Jakarta|10562088",
            "Manila||PH|14.5995|120.9842|Asia/Manila|13923452",
            "Ho Chi Minh City||VN|10.8231|106.6297|Asia/Ho_Chi_Minh|8993082",
            "Hanoi||VN|21.0278|105.8342|Asia/Ho_Chi_Minh|8053663",
            "Hong Kong||HK|22.3193|114.1694|Asia/Hong_Kong|7482500",
            "Shanghai||CN|31.2304|121.4737|Asia/Shanghai|24870895",
            "Beijing||CN|39.9042|116.4074|Asia/Shanghai|21893095",
            "Shenzhen||CN|22.5431|114.0579|Asia/Shanghai|17560061",
            "Guangzhou||CN|23.1291|113.2644|Asia/Shanghai|18676605",
            "Tokyo||JP|35.6762|139.6503|Asia/Tokyo|13960000",
            "Osaka||JP|34.6937|135.5023|Asia/Tokyo|2691185",
            "Seoul||KR|37.5665|126.9780|Asia/Seoul|9776000",
            "Taipei||TW|25.0330|121.5654|Asia/Taipei|2646204",
            "Yangon||MM|16.8661|96.1951|Asia/Yangon|5430000",
            "Phnom Penh||KH|11.5564|104.9282|Asia/Phnom_Penh|2129371",
            "Ulaanbaatar||MN|47.8864|106.9057|Asia/Ulaanbaatar|1466125",

            // --- Europe ---
            "London||GB|51.5074|-0.1278|Europe/London|8982000",
            "Birmingham||GB|52.4862|-1.8904|Europe/London|1141816",
            "Manchester||GB|53.4808|-2.2426|Europe/London|553230",
            "Glasgow||GB|55.8642|-4.2518|Europe/London|635640",
            "Dublin||IE|53.3498|-6.2603|Europe/Dublin|1173179",
            "Paris||FR|48.8566|2.3522|Europe/Paris|2140526",
            "Marseille||FR|43.2965|5.3698|Europe/Paris|870018",
            "Berlin||DE|52.5200|13.4050|Europe/Berlin|3644826",
            "Munich||DE|48.1351|11.5820|Europe/Berlin|1471508",
            "Frankfurt||DE|50.1109|8.6821|Europe/Berlin|753056",
            "Madrid||ES|40.4168|-3.7038|Europe/Madrid|3223334",
            "Barcelona||ES|41.3851|2.1734|Europe/Madrid|1620343",
            "Rome||IT|41.9028|12.4964|Europe/Rome|2872800",
            "Milan||IT|45.4642|9.1900|Europe/Rome|1366180",
            "Amsterdam||NL|52.3676|4.9041|Europe/Amsterdam|872680",
            "Brussels||BE|50.8503|4.3517|Europe/Brussels|1208542",
            "Vienna||AT|48.2082|16.3738|Europe/Vienna|1911191",
            "Zurich||CH|47.3769|8.5417|Europe/Zurich|415367",
            "Geneva||CH|46.2044|6.1432|Europe/Zurich|203856",
            "Stockholm||SE|59.3293|18.0686|Europe/Stockholm|975551",
            "Oslo||NO|59.9139|10.7522|Europe/Oslo|697010",
            "Copenhagen||DK|55.6761|12.5683|Europe/Copenhagen|602481",
            "Helsinki||FI|60.1699|24.9384|Europe/Helsinki|656229",
            "Warsaw||PL|52.2297|21.0122|Europe/Warsaw|1790658",
            "Prague||CZ|50.0755|14.4378|Europe/Prague|1309000",
            "Budapest||HU|47.4979|19.0402|Europe/Budapest|1752286",
            "Bucharest||RO|44.4268|26.1025|Europe/Bucharest|1883425",
            "Athens||GR|37.9838|23.7275|Europe/Athens|664046",
            "Lisbon||PT|38.7223|-9.1393|Europe/Lisbon|544851",
            "Moscow||RU|55.7558|37.6173|Europe/Moscow|12506468",
            "Saint Petersburg||RU|59.9311|30.3609|Europe/Moscow|5383890",
            "Kyiv||UA|50.4501|30.5234|Europe/Kyiv|2884000",

            // --- Africa ---
            "Cairo||EG|30.0444|31.2357|Africa/Cairo|9539000",
            "Lagos||NG|6.5244|3.3792|Africa/Lagos|14862000",
            "Nairobi||KE|-1.2921|36.8219|Africa/Nairobi|4397073",
            "Johannesburg||ZA|-26.2041|28.0473|Africa/Johannesburg|5635127",
            "Cape Town||ZA|-33.9249|18.4241|Africa/Johannesburg|4618000",
            "Durban||ZA|-29.8587|31.0218|Africa/Johannesburg|3442361",
            "Addis Ababa||ET|9.0320|38.7469|Africa/Addis_Ababa|3384569",
            "Accra||GH|5.6037|-0.1870|Africa/Accra|2291352",
            "Casablanca||MA|33.5731|-7.5898|Africa/Casablanca|3359818",
            "Dar es Salaam||TZ|-6.7924|39.2083|Africa/Dar_es_Salaam|6702000",
            "Kampala||UG|0.3476|32.5825|Africa/Kampala|1650800",
            "Port Louis||MU|-20.1609|57.5012|Indian/Mauritius|147066",

            // --- North America ---
            "New York||US|40.7128|-74.0060|America/New_York|8336817",
            "Los Angeles||US|34.0522|-118.2437|America/Los_Angeles|3979576",
            "Chicago||US|41.8781|-87.6298|America/Chicago|2693976",
            "Houston||US|29.7604|-95.3698|America/Chicago|2320268",
            "Phoenix||US|33.4484|-112.0740|America/Phoenix|1680992",
            "Philadelphia||US|39.9526|-75.1652|America/New_York|1584064",
            "San Antonio||US|29.4241|-98.4936|America/Chicago|1547253",
            "San Diego||US|32.7157|-117.1611|America/Los_Angeles|1423851",
            "Dallas||US|32.7767|-96.7970|America/Chicago|1343573",
            "San Jose||US|37.3382|-121.8863|America/Los_Angeles|1021795",
            "Austin||US|30.2672|-97.7431|America/Chicago|978908",
            "San Francisco||US|37.7749|-122.4194|America/Los_Angeles|881549",
            "Seattle||US|47.6062|-122.3321|America/Los_Angeles|753675",
            "Denver||US|39.7392|-104.9903|America/Denver|727211",
            "Boston||US|42.3601|-71.0589|America/New_York|692600",
            "Atlanta||US|33.7490|-84.3880|America/New_York|506811",
            "Miami||US|25.7617|-80.1918|America/New_York|467963",
            "Detroit||US|42.3314|-83.0458|America/New_York|670031",
            "Washington||US|38.9072|-77.0369|America/New_York|705749",
            "Las Vegas||US|36.1699|-115.1398|America/Los_Angeles|651319",
            "Portland||US|45.5152|-122.6784|America/Los_Angeles|654741",
            "Honolulu||US|21.3069|-157.8583|Pacific/Honolulu|345064",
            "Anchorage||US|61.2181|-149.9003|America/Anchorage|291247",
            "Toronto||CA|43.6532|-79.3832|America/Toronto|2794356",
            "Montreal||CA|45.5017|-73.5673|America/Toronto|1762949",
            "Vancouver||CA|49.2827|-123.1207|America/Vancouver|675218",
            "Calgary||CA|51.0447|-114.0719|America/Edmonton|1306784",
            "Ottawa||CA|45.4215|-75.6972|America/Toronto|1017449",
            "Mexico City||MX|19.4326|-99.1332|America/Mexico_City|9209944",
            "Guadalajara||MX|20.6597|-103.3496|America/Mexico_City|1385629",

            // --- South America ---
            "Sao Paulo||BR|-23.5505|-46.6333|America/Sao_Paulo|12325232",
            "Rio de Janeiro||BR|-22.9068|-43.1729|America/Sao_Paulo|6747815",
            "Brasilia||BR|-15.7975|-47.8919|America/Sao_Paulo|3055149",
            "Buenos Aires||AR|-34.6037|-58.3816|America/Argentina/Buenos_Aires|3075646",
            "Santiago||CL|-33.4489|-70.6693|America/Santiago|6257516",
            "Lima||PE|-12.0464|-77.0428|America/Lima|9674755",
            "Bogota||CO|4.7110|-74.0721|America/Bogota|7412566",
            "Caracas||VE|10.4806|-66.9036|America/Caracas|2245744",
            "Quito||EC|-0.1807|-78.4678|America/Guayaquil|1978376",
            "Georgetown||GY|6.8013|-58.1551|America/Guyana|118363",
            "Paramaribo||SR|5.8520|-55.2038|America/Paramaribo|241000",

            // --- Oceania ---
            "Sydney||AU|-33.8688|151.2093|Australia/Sydney|5312163",
            "Melbourne||AU|-37.8136|144.9631|Australia/Melbourne|5078193",
            "Brisbane||AU|-27.4698|153.0251|Australia/Brisbane|2560720",
            "Perth||AU|-31.9505|115.8605|Australia/Perth|2125114",
            "Adelaide||AU|-34.9285|138.6007|Australia/Adelaide|1345777",
            "Canberra||AU|-35.2809|149.1300|Australia/Sydney|431380",
            "Auckland||NZ|-36.8485|174.7633|Pacific/Auckland|1657200",
            "Wellington||NZ|-41.2866|174.7756|Pacific/Auckland|212700",
            "Suva||FJ|-18.1248|178.4501|Pacific/Fiji|93970",
        )
    }
}
