package ua.com.merchik.merchik.ServerExchange

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList

class DirectoryPhotosTest {
    private fun product() = TovarImgList().apply {
        setID("60325242")
        photoTp = "18.0"
        tovarId = " 797131.0 "
        addrId = "123"
        approve = "1.0"
        codeIZA = "12345"
        dt = "1700000000.00"
        hash = "product-hash"
    }

    @Test fun sameServerIdCanHaveSeparatePreviewAndOriginal() {
        val row = product()
        val small = ProductPhoto(row, false)
        val full = ProductPhoto(row, true)
        assertEquals("60325242", small.id)
        assertEquals(small.id, full.id)
        assertNotEquals(small.name, full.name)
        assertEquals("small", StackPhotoDB().also(small::initialize).comment)
        assertEquals("full", StackPhotoDB().also(full::initialize).comment)
        row.setID("60325243")
        assertNotEquals(full.name, ProductPhoto(row, true).name)
    }

    @Test fun productRetainsDirectoryMetadataAndDoesNotBecomeAnUpload() {
        val row = product()
        assertTrue(ProductPhoto.isProduct(row))
        val photo = StackPhotoDB().also(ProductPhoto(row, false)::initialize)
        assertEquals(18, photo.photo_type)
        assertEquals(797131, photo.object_id)
        assertEquals(123, photo.addr_id)
        assertEquals(1, photo.approve)
        assertEquals(0, photo.dvi)
        assertEquals("12345", photo.code_iza)
        assertEquals("product-hash", photo.photo_hash)
        assertEquals(1700000000000L, photo.create_time)
        assertNull(photo.client_id)
        assertNull(photo.time_event)
        row.dvi = "2"
        assertEquals(2, StackPhotoDB().also(ProductPhoto(row, true)::initialize).dvi)
    }

    @Test fun rejectsUnrelatedTypesInvalidIdsAndFractionalProductNumbers() {
        assertFalse(ProductPhoto.isProduct(product().apply { photoTp = "29" }))
        assertThrows(IllegalArgumentException::class.java) {
            ProductPhoto(product().apply { setID("../123") }, false)
        }
        assertThrows(ArithmeticException::class.java) {
            ProductPhoto(product().apply { tovarId = "1.5" }, false)
        }
    }

    @Test fun employeeCacheChecksUserTypeAndVersionWithoutInventingServerId() {
        val employee = EmployeePhoto(123, "/photos/thumb_a.jpg", "Test")
        val photo = StackPhotoDB().apply { photoServerURL = employee.url }
        employee.initialize(photo)
        assertTrue(employee.matches(photo))
        assertEquals(29, photo.photo_type)
        assertEquals(123, photo.user_id)
        assertEquals("Test", photo.userTxt)
        assertNull(photo.photoServerId)
        assertTrue(photo.get_on_server > 0)
        assertFalse(EmployeePhoto(456, employee.url, "Test").matches(photo))
        val changed = EmployeePhoto(123, "/photos/thumb_b.jpg", "Test")
        assertFalse(changed.matches(photo))
        assertNotEquals(employee.name, changed.name)
        photo.photo_type = 18
        assertFalse(employee.matches(photo))
    }
}
