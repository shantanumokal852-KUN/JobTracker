import { Layers } from 'lucide-react';
import { EmptyState } from '../components/ui/EmptyState';
import { PageHeader } from '../components/ui/PageHeader';

interface ModulePlaceholderPageProps {
  title: string;
  description: string;
  phaseLabel: string;
}

export function ModulePlaceholderPage({
  title,
  description,
  phaseLabel,
}: ModulePlaceholderPageProps) {
  return (
    <div>
      <PageHeader title={title} description={description} />
      <EmptyState
        icon={<Layers className="h-5 w-5" />}
        title={`${title} module ready for ${phaseLabel}`}
        description="Routing, authentication, and layout are active. Data and controls for this page will be connected to live API endpoints in its dedicated phase."
      />
    </div>
  );
}
