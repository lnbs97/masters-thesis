import { CenteredMessage } from '../components/CenteredMessage';

export function SessionEnded() {
  return (
    <CenteredMessage title="Deine Sitzung ist beendet">
      Die Studiensitzung ist nicht mehr aktiv. Bitte wende dich an das Studienteam, um
      fortzufahren.
    </CenteredMessage>
  );
}
