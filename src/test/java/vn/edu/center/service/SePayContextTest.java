package vn.edu.center.service;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class SePayContextTest {
 @Test void paymentQrAlwaysUsesConfiguredReceivingAccount(){
  var client=new SePayClient("test-key-not-real","1234567890","TESTBANK");
  var link=client.create(123,100000);
  assertThat(link.paymentLinkId()).isEqualTo("sepay-123");
  assertThat(link.accountNumber()).isEqualTo("1234567890");
  assertThat(link.checkoutUrl()).contains("https://vietqr.app/img","amount=100000");
 }
 @Test void bankEventIdentityIsStable(){assertThat(new SePayClient("", "", "").reference(111)).isEqualTo("SEPAY-111");}
 @Test void blankReceivingAccountNeverProducesAPlaceholderQr(){assertThatThrownBy(()->new SePayClient("key","","BANK").create(123,100000)).isInstanceOf(IllegalStateException.class);}
}
