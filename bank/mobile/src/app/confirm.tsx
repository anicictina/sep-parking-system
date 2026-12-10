import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { ApiError, type QrPreview } from '@/lib/api';
import { formatAmount } from '@/lib/format';
import { useSession } from '@/lib/session';
import { Button, Card, ErrorText, Row, colors } from '@/lib/ui';

/** Shows what the scanned IPS QR code would pay (validated by the bank) and pays it on confirmation. */
export default function ConfirmScreen() {
  const router = useRouter();
  const { payload } = useLocalSearchParams<{ payload: string }>();
  const { user, api, handleAuthError } = useSession();
  const [preview, setPreview] = useState<QrPreview | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [paying, setPaying] = useState(false);
  const submitted = useRef(false);

  useEffect(() => {
    if (!user || !payload) return;
    let active = true;
    api
      .preview(payload)
      .then((result) => active && setPreview(result))
      .catch(async (caught) => {
        if (active && !(await handleAuthError(caught))) {
          setError(caught instanceof ApiError ? caught.message : 'Provera QR koda nije uspela.');
        }
      });
    return () => {
      active = false;
    };
  }, [api, payload, user, handleAuthError]);

  if (!user) {
    return <Redirect href="/" />;
  }

  async function pay() {
    // Guard against a double tap; the bank also accepts only one attempt per QR code.
    if (submitted.current || !payload) return;
    submitted.current = true;
    setPaying(true);
    setError(null);
    try {
      const result = await api.pay(payload);
      router.replace({ pathname: '/result', params: { result: JSON.stringify(result) } });
    } catch (caught) {
      if (!(await handleAuthError(caught))) {
        setError(caught instanceof ApiError ? caught.message : 'Plaćanje nije uspelo.');
      }
      setPaying(false);
    }
  }

  if (!preview && !error) {
    return (
      <View style={styles.center}>
        <ActivityIndicator color={colors.primary} />
        <Text style={styles.muted}>Provera QR koda…</Text>
      </View>
    );
  }

  return (
    <ScrollView contentContainerStyle={styles.container}>
      {preview && !preview.valid ? (
        <Card>
          <Text style={styles.invalidTitle}>QR kôd nije ispravan NBS IPS QR kôd</Text>
          {preview.errors.map((message) => (
            <Text key={message} style={styles.invalidItem}>
              • {message}
            </Text>
          ))}
        </Card>
      ) : null}

      {preview?.valid ? (
        <Card>
          <Text style={styles.amountLabel}>Iznos</Text>
          <Text style={styles.amount}>
            {formatAmount(preview.amount)} {preview.currency}
          </Text>
          <Row label="Primalac" value={preview.payeeName} />
          <Row label="Račun primaoca" value={preview.payeeAccountFormatted} />
          <Row label="Svrha plaćanja" value={preview.purpose} />
          <Row label="Šifra plaćanja" value={preview.paymentCode} />
          <Row label="Poziv na broj" value={preview.reference} />
          <Row label="Platilac" value={user.fullName} />
        </Card>
      ) : null}

      {preview?.valid && !preview.payable && preview.reason ? (
        <View style={styles.warning}>
          <Text style={styles.warningText}>{preview.reason}</Text>
        </View>
      ) : null}

      <ErrorText>{error}</ErrorText>

      {preview?.valid && preview.payable ? <Button title="Plati" onPress={pay} loading={paying} /> : null}
      <Button title="Odustani" variant="secondary" onPress={() => router.back()} disabled={paying} />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingBottom: 40 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  muted: { color: colors.muted, marginTop: 8 },
  amountLabel: { color: colors.muted, fontSize: 13 },
  amount: { fontSize: 32, fontWeight: '700', color: colors.text, marginBottom: 8 },
  invalidTitle: { fontSize: 16, fontWeight: '600', color: colors.danger, marginBottom: 8 },
  invalidItem: { fontSize: 14, color: colors.text, marginTop: 4 },
  warning: { backgroundColor: colors.warningBackground, borderRadius: 10, padding: 14, marginTop: 12 },
  warningText: { color: colors.text, fontSize: 15 },
});
