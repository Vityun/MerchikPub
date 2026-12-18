package ua.com.merchik.merchik.dialogs.EKL

class EKLDataHolder private constructor() {

    var usersPTTWorkAddressId: Int? = null
    var usersPTTWPClientId: String? = null
    var usersPTTWPPttUserId: Int? = null
    var usersPTTWPDataUserId: Int? = null
    var usersPTTWPDataTime: Long? = null
    var usersPTTtovarIdList: List<Int> = emptyList()


    companion object {
        private var instance: EKLDataHolder? = null
        fun instance(): EKLDataHolder {
            if (instance == null) {
                instance = EKLDataHolder()
            }
            return instance!!
        }
    }

    fun init() {
        usersPTTWorkAddressId = null
        usersPTTWPClientId = null
        usersPTTWPPttUserId = null
        usersPTTWPDataUserId = null
        usersPTTWPDataTime = null
        usersPTTtovarIdList = emptyList()
    }
}
